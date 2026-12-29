package it.cinecore.palinsesto.dto;

import it.cinecore.palinsesto.entity.AllocazioneSala;
import it.cinecore.palinsesto.entity.StatoAllocazione;

import java.time.Instant;
import java.util.UUID;

public record AllocazioneSalaResponse(
        UUID allocazioneId,
        UUID eventoId,
        UUID salaId,
        Instant inizio,
        Instant fine,
        StatoAllocazione stato,
        Instant scadeIl
) {
    public static AllocazioneSalaResponse from(AllocazioneSala a) {
        return new AllocazioneSalaResponse(
                a.getId(),
                a.getEventoId(),
                a.getSalaId(),
                a.getInizio(),
                a.getFine(),
                a.getStato(),
                a.getScadeIl()
        );
    }
}