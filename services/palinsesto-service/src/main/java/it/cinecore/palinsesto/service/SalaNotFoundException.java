package it.cinecore.palinsesto.service;

import java.util.UUID;

public class SalaNotFoundException extends RuntimeException {
    public SalaNotFoundException(UUID salaId) {
        super("Sala non trovata: " + salaId);
    }
}