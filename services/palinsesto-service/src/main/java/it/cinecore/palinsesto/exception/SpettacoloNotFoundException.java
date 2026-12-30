package it.cinecore.palinsesto.exception;

import java.util.UUID;

public class SpettacoloNotFoundException extends RuntimeException {
    public SpettacoloNotFoundException(UUID spettacoloId) {
        super("Spettacolo non trovato: " + spettacoloId);
    }
}
