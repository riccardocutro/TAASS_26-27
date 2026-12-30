package it.cinecore.palinsesto.exception;

import java.util.UUID;

public class AllocazioneNotFoundException extends RuntimeException {
    public AllocazioneNotFoundException(UUID allocazioneId) {
        super("Allocazione sala non trovata: " + allocazioneId);
    }
}