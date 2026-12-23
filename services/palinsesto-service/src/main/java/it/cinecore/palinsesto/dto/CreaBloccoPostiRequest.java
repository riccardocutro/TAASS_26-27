package it.cinecore.palinsesto.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

public record CreaBloccoPostiRequest(
        @NotNull(message = "userId obbligatorio")
        UUID userId,
        @NotEmpty(message = "postiIds deve contenere almeno un posto")
        List<@NotNull UUID> postiIds
) {
}