package it.cinecore.palinsesto.service;

import java.util.UUID;

public class SpettacoloNotFoundException extends RuntimeException {
    public SpettacoloNotFoundException(UUID spettacoloId) {
        super("Spettacolo non trovato: " + spettacoloId);
    }
}
