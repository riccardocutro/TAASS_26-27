package it.cinecore.palinsesto.dto;

import java.util.List;
import java.util.UUID;

public record MappaPostiResponse(
        UUID spettacoloId,
        List<PostoDto> posti
) {
}