package it.cinecore.eventi.exception;

import java.util.UUID;

public class SalaNonDisponibileException extends DominioException {

    public SalaNonDisponibileException(UUID salaId, String dettaglio) {
        super("Sala " + salaId + " non disponibile: " + dettaglio);
    }
}