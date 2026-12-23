package it.cinecore.eventi.exception;

import java.time.OffsetDateTime;

/** L'organizzatore prova ad accettare un preventivo oltre la sua validita. */
public class PreventivoScadutoException extends DominioException {

    public PreventivoScadutoException(OffsetDateTime validoFino) {
        super("Il preventivo era valido fino al " + validoFino);
    }
}
