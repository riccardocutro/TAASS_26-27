package it.cinecore.eventi.exception;

import it.cinecore.eventi.entity.StatoPrenotazione;

/** Operazione non ammessa nello stato attuale (es. accettare una prenotazione gia rifiutata). */
public class TransizioneStatoNonValidaException extends DominioException {

    public TransizioneStatoNonValidaException(String operazione, StatoPrenotazione statoAttuale) {
        super("Operazione '" + operazione + "' non ammessa nello stato " + statoAttuale);
    }
}
