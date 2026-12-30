package it.cinecore.palinsesto.exception;

import java.util.UUID;

public class SalaNotFoundException extends RuntimeException {
    public SalaNotFoundException(UUID salaId) {
        super("Sala non trovata: " + salaId);
    }
}