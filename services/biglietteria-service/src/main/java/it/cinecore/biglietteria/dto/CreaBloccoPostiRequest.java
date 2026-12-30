package it.cinecore.biglietteria.dto;

import java.util.List;
import java.util.UUID;

public record CreaBloccoPostiRequest(
        UUID userId,
        List<UUID> postiIds
) {}