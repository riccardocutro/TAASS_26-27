package it.cinecore.palinsesto.service;

import it.cinecore.palinsesto.dto.SpettacoloRiepilogo;
import it.cinecore.palinsesto.entity.Spettacolo;
import it.cinecore.palinsesto.entity.StatoSpettacolo;
import it.cinecore.palinsesto.exception.SalaNotFoundException;
import it.cinecore.palinsesto.exception.SpettacoloNotFoundException;
import it.cinecore.palinsesto.repository.AllocazioneQueryRepository;
import it.cinecore.palinsesto.repository.PostoQueryRepository;
import it.cinecore.palinsesto.repository.SpettacoloRepository;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
public class SpettacoloService {

    private final SpettacoloRepository spettacoloRepository;
    private final AllocazioneQueryRepository allocazioneQueryRepository;
    private final PostoQueryRepository postoQueryRepository;
    private final JdbcClient jdbcClient;

    public SpettacoloService(
            SpettacoloRepository spettacoloRepository,
            AllocazioneQueryRepository allocazioneQueryRepository,
            PostoQueryRepository postoQueryRepository,
            JdbcClient jdbcClient
    ) {
        this.spettacoloRepository = spettacoloRepository;
        this.allocazioneQueryRepository = allocazioneQueryRepository;
        this.postoQueryRepository = postoQueryRepository;
        this.jdbcClient = jdbcClient;
    }

    @Transactional(readOnly = true)
    public Spettacolo getById(UUID spettacoloId) {
        return spettacoloRepository.findById(spettacoloId)
                .orElseThrow(() -> new SpettacoloNotFoundException(spettacoloId));
    }

    @Transactional(readOnly = true)
    public List<SpettacoloRiepilogo> trovaCatalogo(Instant dal, Instant al, StatoSpettacolo stato, UUID salaId) {
        if (dal != null && al != null && !al.isAfter(dal)) {
            throw new IllegalArgumentException("al deve essere successivo a dal");
        }
        StatoSpettacolo filtroStato = stato == null ? StatoSpettacolo.PROGRAMMATO : stato;
        return spettacoloRepository.findByStatoOrderByInizioAscIdAsc(filtroStato).stream()
                .filter(s -> salaId == null || s.getSalaId().equals(salaId))
                .filter(s -> dal == null || !s.getInizio().isBefore(dal))
                .filter(s -> al == null || s.getInizio().isBefore(al))
                .map(SpettacoloRiepilogo::from)
                .toList();
    }

    @Transactional
    public SpettacoloRiepilogo creaSpettacolo(
            UUID salaId, String titolo, Instant inizioRaw, Instant fineRaw, int prezzoBaseCentesimi
    ) {
        Instant now = nowMicros();
        Instant inizio = inizioRaw.truncatedTo(ChronoUnit.MICROS);
        Instant fine = fineRaw.truncatedTo(ChronoUnit.MICROS);
        if (!fine.isAfter(inizio)) {
            throw new IllegalArgumentException("fine deve essere successiva a inizio");
        }
        if (inizio.isBefore(now)) {
            throw new IllegalArgumentException("inizio deve essere nel futuro");
        }

        // Questo lock evita che un evento B2B e un nuovo spettacolo prendano la stessa sala insieme
        allocazioneQueryRepository.lockSalaById(salaId)
                .orElseThrow(() -> new SalaNotFoundException(salaId));
        allocazioneQueryRepository.scadiAllocazioniSala(salaId, now);

        if (allocazioneQueryRepository.existsAllocazioneAttivaOnSala(salaId, inizio, fine, now)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Sala già occupata da un evento in questa fascia");
        }
        boolean sovrapposto = spettacoloRepository.findBySalaIdAndStato(salaId, StatoSpettacolo.PROGRAMMATO).stream()
                .anyMatch(s -> s.getInizio().isBefore(fine) && s.getFine().isAfter(inizio));
        if (sovrapposto) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Esiste già uno spettacolo in sala in questa fascia");
        }

        Spettacolo salvato = spettacoloRepository.save(new Spettacolo(
                salaId, titolo.trim(), inizio, fine, StatoSpettacolo.PROGRAMMATO, prezzoBaseCentesimi
        ));
        return SpettacoloRiepilogo.from(salvato);
    }

    @Transactional
    public SpettacoloRiepilogo cancellaSpettacolo(UUID spettacoloId) {
        Instant now = nowMicros();
        Spettacolo s = spettacoloRepository.findByIdForUpdate(spettacoloId)
                .orElseThrow(() -> new SpettacoloNotFoundException(spettacoloId));

        if (s.getStato() == StatoSpettacolo.CANCELLATO) {
            return SpettacoloRiepilogo.from(s); // idempotente
        }
        if (s.getStato() == StatoSpettacolo.CONCLUSO) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Impossibile cancellare uno spettacolo concluso");
        }

        // Prima marca i blocchi scaduti, poi rilascia solo quelli ATTIVO (i CONFERMATO restano per i futuri rimborsi)
        postoQueryRepository.scadiBlocchi(spettacoloId, now);
        jdbcClient.sql("""
                WITH rilasciati AS (
                    UPDATE blocchi_posti
                    SET stato = 'RILASCIATO'
                    WHERE spettacolo_id = :spettacoloId AND stato = 'ATTIVO'
                    RETURNING id
                )
                UPDATE blocchi_posti_dettagli
                SET attivo = FALSE
                WHERE blocco_id IN (SELECT id FROM rilasciati)
                """)
                .param("spettacoloId", spettacoloId)
                .update();

        s.cancella();
        return SpettacoloRiepilogo.from(s);
    }

    private Instant nowMicros() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
}
