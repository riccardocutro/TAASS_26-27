package it.cinecore.biglietteria.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

public record SpettacoloRiepilogo(
        UUID spettacoloId,
        String titolo,
        UUID salaId,
        OffsetDateTime inizio,
        OffsetDateTime fine,
        String stato,
        int prezzoBaseCentesimi
) {}