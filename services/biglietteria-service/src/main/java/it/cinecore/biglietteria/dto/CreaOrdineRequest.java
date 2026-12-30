package it.cinecore.biglietteria.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

public record CreaOrdineRequest(
        @NotNull UUID userId,
        @NotNull UUID spettacoloId,
        @NotBlank String idempotencyKey,
        @NotEmpty @Valid List<PostoRichiesto> posti
) {
    public record PostoRichiesto(
            @NotNull UUID postoId,
            @NotBlank String codicePosto
    ) {}
}