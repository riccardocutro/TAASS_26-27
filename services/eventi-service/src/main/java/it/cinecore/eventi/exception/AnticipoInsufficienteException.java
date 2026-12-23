package it.cinecore.eventi.exception;

import java.time.OffsetDateTime;

/** Violazione della policy: la sala va richiesta con almeno 14 giorni di anticipo. */
public class AnticipoInsufficienteException extends DominioException {

    public AnticipoInsufficienteException(OffsetDateTime inizioRichiesto, OffsetDateTime primaDataUtile) {
        super("L'evento deve iniziare non prima del " + primaDataUtile
                + " (14 giorni di anticipo); richiesto: " + inizioRichiesto);
    }
}