package it.cinecore.eventi.exception;

import java.util.UUID;

public class ConfermaSalaFallitaException extends DominioException {

    public ConfermaSalaFallitaException(UUID allocazioneId, String dettaglio) {
        super("Conferma dell'allocazione " + allocazioneId + " fallita: " + dettaglio);
    }
}