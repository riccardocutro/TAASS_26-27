package it.cinecore.palinsesto.exception;

import java.util.UUID;

public class BloccoNotFoundException extends RuntimeException {
    public BloccoNotFoundException(UUID bloccoId) {
        super("Blocco posti non trovato: " + bloccoId);
    }
}