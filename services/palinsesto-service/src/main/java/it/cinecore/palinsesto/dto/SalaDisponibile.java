package it.cinecore.palinsesto.dto;

import java.util.UUID;

public record SalaDisponibile(
        UUID salaId,
        String nome,
        int capienza,
        boolean richiedeRiallocazione
) {
}