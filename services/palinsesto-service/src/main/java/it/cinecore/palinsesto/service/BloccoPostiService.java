package it.cinecore.palinsesto.service;

import it.cinecore.palinsesto.dto.BloccoPostiResponse;
import it.cinecore.palinsesto.dto.CreaBloccoPostiRequest;
import it.cinecore.palinsesto.dto.MappaPostiResponse;
import it.cinecore.palinsesto.entity.*;
import it.cinecore.palinsesto.exception.BloccoConflictException;
import it.cinecore.palinsesto.exception.BloccoNotFoundException;
import it.cinecore.palinsesto.exception.SpettacoloNotFoundException;
import it.cinecore.palinsesto.repository.*;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class BloccoPostiService {

    private static final String UQ_IDEMPOTENCY = "uq_blocchi_spettacolo_idempotency";
    private static final String UQ_POSTO_OCCUPATO = "uq_spettacolo_posto_occupato";

    private final SpettacoloRepository spettacoloRepository;
    private final PostoRepository postoRepository;
    private final PostoQueryRepository postoQueryRepository;
    private final BloccoPostiRepository bloccoRepository;
    private final BloccoPostiDettaglioRepository dettaglioRepository;
    private final TransactionTemplate transactionTemplate;
    private final Duration bloccoTtl;
    private final AllocazioneQueryRepository allocazioneQueryRepository;

    public BloccoPostiService(
            SpettacoloRepository spettacoloRepository,
            PostoRepository postoRepository,
            PostoQueryRepository postoQueryRepository,
            BloccoPostiRepository bloccoRepository,
            BloccoPostiDettaglioRepository dettaglioRepository,
            TransactionTemplate transactionTemplate,
            @Value("${palinsesto.blocchi.ttl:10m}") Duration bloccoTtl,
            AllocazioneQueryRepository allocazioneQueryRepository
    ) {
        this.spettacoloRepository = spettacoloRepository;
        this.postoRepository = postoRepository;
        this.postoQueryRepository = postoQueryRepository;
        this.bloccoRepository = bloccoRepository;
        this.dettaglioRepository = dettaglioRepository;
        this.transactionTemplate = transactionTemplate;
        this.bloccoTtl = bloccoTtl;
        this.allocazioneQueryRepository = allocazioneQueryRepository;
    }

    @Transactional(readOnly = true)
    public MappaPostiResponse getPostiSpettacolo(UUID spettacoloId) {
        if (!spettacoloRepository.existsById(spettacoloId)) {
            throw new SpettacoloNotFoundException(spettacoloId);
        }
        return new MappaPostiResponse(
                spettacoloId,
                postoQueryRepository.findStatoPostiBySpettacolo(spettacoloId, nowMicros())
        );
    }


    public BloccoPostiResponse creaBlocco(
            UUID spettacoloId,
            String idempotencyKey,
            CreaBloccoPostiRequest request
    ) {
        String key = idempotencyKey == null ? "" : idempotencyKey.trim();
        if (key.isEmpty() || key.length() > 128) {
            throw new IllegalArgumentException("Header Idempotency-Key non valido (1..128 caratteri)");
        }

        List<UUID> postiOrdinati = request.postiIds().stream().distinct().sorted().toList();
        if (postiOrdinati.size() != request.postiIds().size()) {
            throw new IllegalArgumentException("postiIds contiene duplicati");
        }

        try {
            return transactionTemplate.execute(status ->
                    creaBloccoInTx(spettacoloId, key, request.userId(), postiOrdinati));
        } catch (DataIntegrityViolationException ex) {
            String constraint = extractConstraintName(ex);
            if (UQ_IDEMPOTENCY.equals(constraint)) {
                return recuperaBloccoIdempotente(spettacoloId, key, request.userId(), postiOrdinati);
            }
            if (UQ_POSTO_OCCUPATO.equals(constraint)) {
                throw new BloccoConflictException("Uno o più posti richiesti sono già bloccati o venduti");
            }
            throw ex;
        }
    }

    private BloccoPostiResponse creaBloccoInTx(
            UUID spettacoloId,
            String key,
            UUID userId,
            List<UUID> postiOrdinati
    ) {
        Instant now = nowMicros();
        allocazioneQueryRepository.lockSpettacoloForShare(spettacoloId);

        Spettacolo spettacolo = spettacoloRepository.findById(spettacoloId)
                .orElseThrow(() -> new SpettacoloNotFoundException(spettacoloId));

        postoQueryRepository.scadiBlocchi(spettacoloId, now);

        Optional<BloccoPosti> existing = bloccoRepository.findBySpettacoloIdAndIdempotencyKey(spettacoloId, key);
        if (existing.isPresent()) {
            return validaERestituisciEsistente(existing.get(), userId, postiOrdinati);
        }

        if (spettacolo.getStato() != StatoSpettacolo.PROGRAMMATO) {
            throw new BloccoConflictException("Spettacolo non prenotabile (stato: " + spettacolo.getStato() + ")");
        }

        List<Posto> posti = postoRepository.findAllByIdInAndSalaId(postiOrdinati, spettacolo.getSalaId());
        if (posti.size() != postiOrdinati.size()) {
            throw new IllegalArgumentException("Uno o più posti non esistono o non appartengono alla sala dello spettacolo");
        }

        BloccoPosti blocco = bloccoRepository.saveAndFlush(
                new BloccoPosti(spettacoloId, userId, key, now, now.plus(bloccoTtl))
        );

        List<BloccoPostiDettaglio> dettagli = postiOrdinati.stream()
                .map(postoId -> new BloccoPostiDettaglio(blocco.getId(), spettacoloId, postoId))
                .toList();
        dettaglioRepository.saveAllAndFlush(dettagli);

        return BloccoPostiResponse.from(blocco, postiOrdinati);
    }

    private BloccoPostiResponse recuperaBloccoIdempotente(
            UUID spettacoloId,
            String key,
            UUID userId,
            List<UUID> postiOrdinati
    ) {
        return transactionTemplate.execute(status -> {
            BloccoPosti existing = bloccoRepository.findBySpettacoloIdAndIdempotencyKey(spettacoloId, key)
                    .orElseThrow(() -> new BloccoConflictException("Conflitto di idempotenza, riprovare"));
            return validaERestituisciEsistente(existing, userId, postiOrdinati);
        });
    }

    private BloccoPostiResponse validaERestituisciEsistente(
            BloccoPosti existing,
            UUID userId,
            List<UUID> postiOrdinati
    ) {
        List<UUID> existingPosti = dettaglioRepository.findPostiIdsByBloccoId(existing.getId());
        if (!existing.getUserId().equals(userId) || !existingPosti.equals(postiOrdinati)) {
            throw new BloccoConflictException("Idempotency-Key già utilizzata con payload diverso");
        }
        return BloccoPostiResponse.from(existing, existingPosti);
    }

    @Transactional(noRollbackFor = BloccoConflictException.class)
    public BloccoPostiResponse confermaBlocco(UUID bloccoId) {
        Instant now = nowMicros();
        BloccoPosti blocco = bloccoRepository.findByIdForUpdate(bloccoId)
                .orElseThrow(() -> new BloccoNotFoundException(bloccoId));
        List<UUID> postiIds = dettaglioRepository.findPostiIdsByBloccoId(bloccoId);

        return switch (blocco.getStato()) {
            case CONFERMATO -> BloccoPostiResponse.from(blocco, postiIds);
            case RILASCIATO -> throw new BloccoConflictException("Il blocco è già stato rilasciato");
            case SCADUTO -> throw new BloccoConflictException("Il blocco è scaduto");
            case ATTIVO -> {
                if (!blocco.getScadeIl().isAfter(now)) {
                    blocco.segnaScaduto();
                    dettaglioRepository.disattivaByBloccoId(bloccoId);
                    throw new BloccoConflictException("Il blocco è scaduto alle " + blocco.getScadeIl());
                }
                blocco.conferma();
                yield BloccoPostiResponse.from(blocco, postiIds);
            }
        };
    }

    @Transactional
    public void rilasciaBlocco(UUID bloccoId) {
        Instant now = nowMicros();
        BloccoPosti blocco = bloccoRepository.findByIdForUpdate(bloccoId)
                .orElseThrow(() -> new BloccoNotFoundException(bloccoId));

        switch (blocco.getStato()) {
            case CONFERMATO -> throw new BloccoConflictException("Impossibile rilasciare un blocco già confermato");
            case RILASCIATO, SCADUTO -> {
                // Idempotente: nessuna azione
            }
            case ATTIVO -> {
                if (!blocco.getScadeIl().isAfter(now)) {
                    blocco.segnaScaduto();
                } else {
                    blocco.rilascia();
                }
                dettaglioRepository.disattivaByBloccoId(bloccoId);
            }
        }
    }

    private Instant nowMicros() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    private String extractConstraintName(DataIntegrityViolationException ex) {
        Throwable cause = ex.getCause();
        while (cause != null) {
            if (cause instanceof ConstraintViolationException hEx && hEx.getConstraintName() != null) {
                return hEx.getConstraintName();
            }
            cause = cause.getCause();
        }
        String msg = ex.getMostSpecificCause().getMessage();
        if (msg != null) {
            if (msg.contains(UQ_IDEMPOTENCY)) return UQ_IDEMPOTENCY;
            if (msg.contains(UQ_POSTO_OCCUPATO)) return UQ_POSTO_OCCUPATO;
        }
        return "";
    }
}
