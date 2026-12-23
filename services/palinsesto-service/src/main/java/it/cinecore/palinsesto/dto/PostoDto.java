package it.cinecore.palinsesto.dto;

import it.cinecore.palinsesto.entity.StatoPosto;

import java.util.UUID;

public record PostoDto(
        UUID postoId,
        String codice,
        StatoPosto stato
) {
}