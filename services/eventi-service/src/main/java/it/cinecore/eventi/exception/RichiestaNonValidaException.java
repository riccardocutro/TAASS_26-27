package it.cinecore.eventi.exception;

/** Dati della richiesta incoerenti (es. fine prima dell'inizio, nessun partecipante). */
public class RichiestaNonValidaException extends DominioException {

    public RichiestaNonValidaException(String messaggio) {
        super(messaggio);
    }
}
