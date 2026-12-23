package it.cinecore.palinsesto.dto;

import it.cinecore.palinsesto.entity.BloccoPosti;
import it.cinecore.palinsesto.entity.StatoBlocco;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record BloccoPostiResponse(
        UUID bloccoId,
        UUID spettacoloId,
        List<UUID> postiIds,
        StatoBlocco stato,
        Instant scadeIl
) {
    public static BloccoPostiResponse from(BloccoPosti b, List<UUID> postiIds) {
        return new BloccoPostiResponse(
                b.getId(),
                b.getSpettacoloId(),
                postiIds,
                b.getStato(),
                b.getScadeIl()
        );
    }
}