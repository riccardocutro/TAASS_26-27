package it.cinecore.eventi.entity;

import it.cinecore.eventi.exception.RichiestaNonValidaException;
import jakarta.persistence.Embeddable;

/**
 * Value object: l'organizzatore che richiede l'evento.
 * Immutabile (record) e salvato nella stessa tabella della prenotazione (@Embeddable).
 */
@Embeddable
public record ClienteAziendale(String ragioneSociale, String emailReferente) {

    public ClienteAziendale {
        if (ragioneSociale == null || ragioneSociale.isBlank()) {
            throw new RichiestaNonValidaException("La ragione sociale e obbligatoria");
        }
        if (emailReferente == null || emailReferente.isBlank()) {
            throw new RichiestaNonValidaException("L'email del referente e obbligatoria");
        }
    }
}