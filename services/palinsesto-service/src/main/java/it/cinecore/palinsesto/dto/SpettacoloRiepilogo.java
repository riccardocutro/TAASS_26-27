package it.cinecore.palinsesto.dto;

import it.cinecore.palinsesto.entity.Spettacolo;
import it.cinecore.palinsesto.entity.StatoSpettacolo;

import java.time.Instant;
import java.util.UUID;

public record SpettacoloRiepilogo(
        UUID spettacoloId,
        String titolo,
        UUID salaId,
        Instant inizio,
        Instant fine,
        StatoSpettacolo stato,
        int prezzoBaseCentesimi
) {
    public static SpettacoloRiepilogo from(Spettacolo s) {
        return new SpettacoloRiepilogo(
                s.getId(),
                s.getTitolo(),
                s.getSalaId(),
                s.getInizio(),
                s.getFine(),
                s.getStato(),
                s.getPrezzoBaseCentesimi()
        );
    }
}
