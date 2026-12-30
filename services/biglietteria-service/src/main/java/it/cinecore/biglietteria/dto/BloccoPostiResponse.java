package it.cinecore.biglietteria.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record BloccoPostiResponse(
        UUID bloccoId,
        UUID spettacoloId,
        List<UUID> postiIds,
        String stato,
        Instant scadeIl
) {}