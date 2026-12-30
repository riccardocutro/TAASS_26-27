package it.cinecore.biglietteria.service;

import java.util.UUID;

public class OrdineNotFoundException extends RuntimeException {
    public OrdineNotFoundException(UUID ordineId) {
        super("Ordine non trovato: " + ordineId);
    }
}