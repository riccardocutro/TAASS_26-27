package it.cinecore.palinsesto.service;

import it.cinecore.palinsesto.dto.AllocazioneSalaResponse;
import it.cinecore.palinsesto.dto.CreaAllocazioneSalaRequest;
import it.cinecore.palinsesto.dto.SalaDisponibile;
import it.cinecore.palinsesto.entity.AllocazioneSala;
import it.cinecore.palinsesto.exception.AllocazioneConflictException;
import it.cinecore.palinsesto.exception.AllocazioneNotFoundException;
import it.cinecore.palinsesto.exception.AllocazioneScadutaException;
import it.cinecore.palinsesto.exception.SalaNotFoundException;
import it.cinecore.palinsesto.repository.AllocazioneQueryRepository;
import it.cinecore.palinsesto.repository.AllocazioneQueryRepository.AllocazioneAttivaRow;
import it.cinecore.palinsesto.repository.AllocazioneQueryRepository.Intervallo;
import it.cinecore.palinsesto.repository.AllocazioneQueryRepository.SalaRow;
import it.cinecore.palinsesto.repository.AllocazioneQueryRepository.SpettacoloRow;
import it.cinecore.palinsesto.repository.AllocazioneSalaRepository;
import it.cinecore.palinsesto.repository.PostoQueryRepository;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class AllocazioneSalaService {

    private static final String UQ_IDEMPOTENCY = "uq_allocazioni_idempotency";
    private static final String EX_SALA_INTERVALLO = "ex_allocazioni_sala_intervallo";

    private final AllocazioneSalaRepository allocazioneRepository;
    private final AllocazioneQueryRepository queryRepository;
    private final PostoQueryRepository postoQueryRepository;
    private final TransactionTemplate transactionTemplate;
    private final Duration allocazioneTtl;

    public AllocazioneSalaService(
            AllocazioneSalaRepository allocazioneRepository,
            AllocazioneQueryRepository queryRepository,
            PostoQueryRepository postoQueryRepository,
            TransactionTemplate transactionTemplate,
            @Value("${palinsesto.allocazioni.ttl:24h}") Duration allocazioneTtl
    ) {
        this.allocazioneRepository = allocazioneRepository;
        this.queryRepository = queryRepository;
        this.postoQueryRepository = postoQueryRepository;
        this.transactionTemplate = transactionTemplate;
        this.allocazioneTtl = allocazioneTtl;
    }

    @Transactional(readOnly = true)
    public List<SalaDisponibile> trovaSaleDisponibili(
            Instant inizioRaw, Instant fineRaw, Integer capienzaMin
    ) {
        Instant inizio = inizioRaw.truncatedTo(ChronoUnit.MICROS);
        Instant fine = fineRaw.truncatedTo(ChronoUnit.MICROS);
        if (!fine.isAfter(inizio)) {
            throw new IllegalArgumentException("fine deve essere successiva a inizio");
        }
        if (capienzaMin != null && capienzaMin < 1) {
            throw new IllegalArgumentException("capienzaMin deve essere almeno 1");
        }

        Instant now = nowMicros();
        List<SalaRow> sale = queryRepository.findAllSaleOrderByCapienza();
        Set<UUID> saleConAllocazione = queryRepository.findAllocazioniAttiveInIntervallo(inizio, fine, now)
                .stream()
                .map(AllocazioneAttivaRow::salaId)
                .collect(java.util.stream.Collectors.toSet());
        List<SpettacoloRow> spettacoliInFascia = queryRepository.findSpettacoliProgrammatiInIntervallo(inizio, fine);

        List<SalaDisponibile> risultato = new ArrayList<>();
        for (SalaRow sala : sale) {
            if (capienzaMin != null && sala.capienza() < capienzaMin) {
                continue;
            }
            if (saleConAllocazione.contains(sala.id())) {
                continue;
            }
            List<SpettacoloRow> conflitti = spettacoliInFascia.stream()
                    .filter(s -> s.salaId().equals(sala.id()))
                    .toList();
            if (conflitti.isEmpty()) {
                risultato.add(new SalaDisponibile(sala.id(), sala.nome(), sala.capienza(), false));
                continue;
            }
            if (pianificaRiallocazione(sala.id(), conflitti, sale, now).isPresent()) {
                risultato.add(new SalaDisponibile(sala.id(), sala.nome(), sala.capienza(), true));
            }
        }
        return risultato;
    }

    public AllocazioneSalaResponse creaAllocazione(UUID idempotencyKey, CreaAllocazioneSalaRequest request) {
        Instant inizio = request.inizio().truncatedTo(ChronoUnit.MICROS);
        Instant fine = request.fine().truncatedTo(ChronoUnit.MICROS);
        if (!fine.isAfter(inizio)) {
            throw new IllegalArgumentException("fine deve essere successiva a inizio");
        }

        try {
            return transactionTemplate.execute(status ->
                    creaAllocazioneInTx(idempotencyKey, request.eventoId(), request.salaId(),
                            inizio, fine, request.numeroPartecipanti()));
        } catch (DataAccessException ex) {
            String constraint = extractConstraintViolation(ex);
            if (UQ_IDEMPOTENCY.equals(constraint)) {
                return recuperaIdempotente(idempotencyKey, request.eventoId(), request.salaId(),
                        inizio, fine, request.numeroPartecipanti());
            }
            if (EX_SALA_INTERVALLO.equals(constraint)) {
                throw new AllocazioneConflictException("Sala già opzionata o confermata nella fascia richiesta");
            }
            throw ex;
        }
    }

    private AllocazioneSalaResponse creaAllocazioneInTx(
            UUID idempotencyKey,
            UUID eventoId,
            UUID salaId,
            Instant inizio,
            Instant fine,
            int numeroPartecipanti
    ) {
        Instant now = nowMicros();
        SalaRow sala = queryRepository.lockSalaById(salaId)
                .orElseThrow(() -> new SalaNotFoundException(salaId));

        Optional<AllocazioneSala> existing = allocazioneRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return validaERestituisciEsistente(existing.get(), eventoId, salaId, inizio, fine, numeroPartecipanti);
        }

        queryRepository.scadiAllocazioniSala(salaId, now);

        if (sala.capienza() < numeroPartecipanti) {
            throw new AllocazioneConflictException(
                    "Capienza insufficiente: la sala ha " + sala.capienza()
                            + " posti, richiesti " + numeroPartecipanti
            );
        }

        if (queryRepository.existsAllocazioneAttivaOnSala(salaId, inizio, fine, now)) {
            throw new AllocazioneConflictException("Sala già opzionata o confermata nella fascia richiesta");
        }

        List<SpettacoloRow> conflitti = queryRepository.findSpettacoliProgrammatiInIntervallo(inizio, fine).stream()
                .filter(s -> s.salaId().equals(salaId))
                .toList();
        if (!conflitti.isEmpty()) {
            List<SalaRow> sale = queryRepository.findAllSaleOrderByCapienza();
            if (pianificaRiallocazione(salaId, conflitti, sale, now).isEmpty()) {
                throw new AllocazioneConflictException(
                        "Sala occupata da spettacoli non riallocabili in un'altra sala"
                );
            }
        }

        AllocazioneSala allocazione = allocazioneRepository.saveAndFlush(
                new AllocazioneSala(
                        eventoId, salaId, idempotencyKey, inizio, fine,
                        numeroPartecipanti, now, now.plus(allocazioneTtl)
                )
        );
        return AllocazioneSalaResponse.from(allocazione);
    }

    private AllocazioneSalaResponse recuperaIdempotente(
            UUID idempotencyKey,
            UUID eventoId,
            UUID salaId,
            Instant inizio,
            Instant fine,
            int numeroPartecipanti
    ) {
        return transactionTemplate.execute(status -> {
            AllocazioneSala existing = allocazioneRepository.findByIdempotencyKey(idempotencyKey)
                    .orElseThrow(() -> new AllocazioneConflictException("Conflitto di idempotenza, riprovare"));
            return validaERestituisciEsistente(existing, eventoId, salaId, inizio, fine, numeroPartecipanti);
        });
    }

    private AllocazioneSalaResponse validaERestituisciEsistente(
            AllocazioneSala existing,
            UUID eventoId,
            UUID salaId,
            Instant inizio,
            Instant fine,
            int numeroPartecipanti
    ) {
        boolean samePayload = existing.getEventoId().equals(eventoId)
                && existing.getSalaId().equals(salaId)
                && existing.getInizio().equals(inizio)
                && existing.getFine().equals(fine)
                && existing.getNumeroPartecipanti() == numeroPartecipanti;
        if (!samePayload) {
            throw new AllocazioneConflictException("Idempotency-Key già utilizzata con payload diverso");
        }
        return AllocazioneSalaResponse.from(existing);
    }

    @Transactional(noRollbackFor = AllocazioneScadutaException.class)
    public AllocazioneSalaResponse confermaAllocazione(UUID allocazioneId) {
        Instant now = nowMicros();
        // Ordine globale fisso dei lock: sale -> allocazioni_sala -> spettacoli -> blocchi_posti
        queryRepository.lockAllSaleOrdered();

        AllocazioneSala allocazione = allocazioneRepository.findByIdForUpdate(allocazioneId)
                .orElseThrow(() -> new AllocazioneNotFoundException(allocazioneId));

        return switch (allocazione.getStato()) {
            case CONFERMATA -> AllocazioneSalaResponse.from(allocazione);
            case RILASCIATA -> throw new AllocazioneConflictException("L'allocazione è già stata rilasciata");
            case SCADUTA -> throw new AllocazioneConflictException("L'allocazione è scaduta");
            case OPZIONATA -> {
                if (!allocazione.getScadeIl().isAfter(now)) {
                    allocazione.segnaScaduta();
                    throw new AllocazioneScadutaException(
                            "L'opzione sulla sala è scaduta il " + allocazione.getScadeIl()
                    );
                }

                List<SpettacoloRow> conflitti = queryRepository
                        .lockSpettacoliProgrammatiInIntervallo(allocazione.getInizio(), allocazione.getFine())
                        .stream()
                        .filter(s -> s.salaId().equals(allocazione.getSalaId()))
                        .toList();

                if (!conflitti.isEmpty()) {
                    for (SpettacoloRow sp : conflitti) {
                        postoQueryRepository.scadiBlocchi(sp.id(), now);
                    }
                    List<SalaRow> sale = queryRepository.findAllSaleOrderByCapienza();
                    PianoRiallocazione piano = pianificaRiallocazione(allocazione.getSalaId(), conflitti, sale, now)
                            .orElseThrow(() -> new AllocazioneConflictException(
                                    "Riallocazione degli spettacoli non più possibile"
                            ));

                    for (SpettacoloRow sp : conflitti) {
                        UUID salaDestId = piano.assegnazioni().get(sp.id());
                        int attesi = piano.postiOccupati().get(sp.id()).size();
                        if (attesi > 0) {
                            int spostati = queryRepository.spostaPostiAttivi(sp.id(), sp.salaId(), salaDestId);
                            if (spostati != attesi) {
                                throw new IllegalStateException(
                                        "Rimappatura posti incompleta per spettacolo " + sp.id()
                                                + ": attesi " + attesi + ", spostati " + spostati
                                );
                            }
                        }
                        queryRepository.spostaSpettacoloInSala(sp.id(), salaDestId);
                    }
                }

                allocazione.conferma();
                yield AllocazioneSalaResponse.from(allocazione);
            }
        };
    }

    @Transactional
    public void rilasciaAllocazione(UUID allocazioneId) {
        Instant now = nowMicros();
        AllocazioneSala allocazione = allocazioneRepository.findByIdForUpdate(allocazioneId)
                .orElseThrow(() -> new AllocazioneNotFoundException(allocazioneId));

        switch (allocazione.getStato()) {
            case CONFERMATA -> throw new AllocazioneConflictException(
                    "Impossibile rilasciare un'allocazione già confermata"
            );
            case RILASCIATA, SCADUTA -> {
                // Idempotente
            }
            case OPZIONATA -> {
                if (!allocazione.getScadeIl().isAfter(now)) {
                    allocazione.segnaScaduta();
                } else {
                    allocazione.rilascia();
                }
            }
        }
    }

    private record PianoRiallocazione(
            Map<UUID, UUID> assegnazioni,
            Map<UUID, Set<String>> postiOccupati
    ) {}

    private Optional<PianoRiallocazione> pianificaRiallocazione(
            UUID salaOrigineId,
            List<SpettacoloRow> conflitti,
            List<SalaRow> tutteLeSale,
            Instant now
    ) {
        List<SalaRow> candidate = tutteLeSale.stream()
                .filter(s -> !s.id().equals(salaOrigineId))
                .toList();
        if (candidate.isEmpty()) {
            return Optional.empty();
        }

        Instant rangeStart = conflitti.stream().map(SpettacoloRow::inizio).min(Instant::compareTo).orElseThrow();
        Instant rangeEnd = conflitti.stream().map(SpettacoloRow::fine).max(Instant::compareTo).orElseThrow();

        Map<UUID, List<Intervallo>> occupazioniPerSala = new HashMap<>();
        for (AllocazioneAttivaRow a : queryRepository.findAllocazioniAttiveInIntervallo(rangeStart, rangeEnd, now)) {
            occupazioniPerSala.computeIfAbsent(a.salaId(), k -> new ArrayList<>()).add(a.intervallo());
        }
        for (SpettacoloRow s : queryRepository.findSpettacoliProgrammatiInIntervallo(rangeStart, rangeEnd)) {
            occupazioniPerSala.computeIfAbsent(s.salaId(), k -> new ArrayList<>()).add(s.intervallo());
        }

        Map<UUID, Set<String>> postiPerSala = queryRepository.findCoordinatePostiPerSala(
                candidate.stream().map(SalaRow::id).toList()
        );

        Map<UUID, Set<String>> occupatiPerSpettacolo = new HashMap<>();
        for (SpettacoloRow sp : conflitti) {
            occupatiPerSpettacolo.put(sp.id(), queryRepository.findCoordinatePostiOccupati(sp.id(), now));
        }

        List<SpettacoloRow> ordinati = conflitti.stream()
                .sorted(Comparator
                        .<SpettacoloRow>comparingInt(s -> occupatiPerSpettacolo.get(s.id()).size()).reversed()
                        .thenComparing(SpettacoloRow::inizio)
                        .thenComparing(SpettacoloRow::id))
                .toList();

        Map<UUID, UUID> assegnazioni = new LinkedHashMap<>();
        for (SpettacoloRow sp : ordinati) {
            Set<String> richiesti = occupatiPerSpettacolo.get(sp.id());
            Intervallo fasciaSp = sp.intervallo();
            UUID scelta = null;

            for (SalaRow dest : candidate) {
                Set<String> disponibili = postiPerSala.getOrDefault(dest.id(), Set.of());
                if (!disponibili.containsAll(richiesti)) {
                    continue;
                }
                boolean libera = occupazioniPerSala.getOrDefault(dest.id(), List.of()).stream()
                        .noneMatch(occ -> occ.sovrappone(fasciaSp));
                if (libera) {
                    scelta = dest.id();
                    break;
                }
            }
            if (scelta == null) {
                return Optional.empty();
            }
            assegnazioni.put(sp.id(), scelta);
            occupazioniPerSala.computeIfAbsent(scelta, k -> new ArrayList<>()).add(fasciaSp);
        }

        return Optional.of(new PianoRiallocazione(assegnazioni, occupatiPerSpettacolo));
    }

    private Instant nowMicros() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    private String extractConstraintViolation(Throwable ex) {
        Throwable cause = ex;
        while (cause != null) {
            if (cause instanceof ConstraintViolationException hEx && hEx.getConstraintName() != null) {
                return hEx.getConstraintName();
            }
            if (cause instanceof SQLException sqlEx) {
                String msg = sqlEx.getMessage() == null ? "" : sqlEx.getMessage();
                if ("23P01".equals(sqlEx.getSQLState()) || msg.contains(EX_SALA_INTERVALLO)) {
                    return EX_SALA_INTERVALLO;
                }
                if ("23505".equals(sqlEx.getSQLState()) && msg.contains(UQ_IDEMPOTENCY)) {
                    return UQ_IDEMPOTENCY;
                }
            }
            cause = cause.getCause();
        }
        String msg = ex.getMessage() == null ? "" : ex.getMessage();
        if (msg.contains(EX_SALA_INTERVALLO)) return EX_SALA_INTERVALLO;
        if (msg.contains(UQ_IDEMPOTENCY)) return UQ_IDEMPOTENCY;
        return "";
    }
}