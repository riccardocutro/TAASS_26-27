package it.cinecore.palinsesto.dto;


import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.UUID;

public record CreaAllocazioneSalaRequest(
        @NotNull(message = "eventoId obbligatorio")
        UUID eventoId,
        @NotNull(message = "salaId obbligatorio")
        UUID salaId,
        @NotNull(message = "inizio obbligatorio")
        Instant inizio,
        @NotNull(message = "fine obbligatorio")
        Instant fine,
        @Min(value = 1, message = "numeroPartecipanti deve essere almeno 1")
        int numeroPartecipanti
) {
}