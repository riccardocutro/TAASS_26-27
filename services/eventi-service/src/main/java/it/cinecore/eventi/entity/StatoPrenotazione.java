package it.cinecore.eventi.entity;

public enum StatoPrenotazione {

    /** Richiesta registrata, sala non ancora opzionata. */
    RICHIESTA,

    /** Nessuna sala adatta nella fascia richiesta: la richiesta si chiude qui. */
    NON_DISPONIBILE,

    /** Sala opzionata sul Palinsesto e preventivo inviato all'organizzatore. */
    PREVENTIVO_EMESSO,

    /** L'organizzatore ha rifiutato il preventivo. */
    RIFIUTATA,

    /** Il preventivo non e stato accettato entro la sua validita. */
    SCADUTA,

    /** Acconto pagato, in attesa della conferma definitiva della sala. */
    ACCONTO_PAGATO,

    /** Sala confermata dal Palinsesto: l'evento si terra. */
    CONFERMATA,

    /** La conferma della sala e fallita: acconto rimborsato, prenotazione chiusa. */
    ANNULLATA;

    /** true per gli stati da cui non si esce piu. */
    public boolean isFinale() {
        return this == NON_DISPONIBILE || this == RIFIUTATA || this == SCADUTA
                || this == CONFERMATA || this == ANNULLATA;
    }
}
