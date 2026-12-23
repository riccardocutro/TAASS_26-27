package it.cinecore.eventi.entity;

import jakarta.persistence.Embeddable;

import java.time.OffsetDateTime;

/**
 * Value object: l'offerta economica inviata all'organizzatore.
 * Immutabile: un preventivo diverso e un nuovo oggetto, non una modifica di questo.
 * Gli importi sono in centesimi, come nel contratto del Palinsesto.
 */
@Embeddable
public record Preventivo(long totaleCentesimi, long accontoCentesimi, OffsetDateTime validoFino) {

    public Preventivo {
        if (totaleCentesimi <= 0) {
            throw new IllegalArgumentException("Il totale del preventivo deve essere positivo");
        }
        if (accontoCentesimi <= 0 || accontoCentesimi > totaleCentesimi) {
            throw new IllegalArgumentException("L'acconto deve essere positivo e non superiore al totale");
        }
        if (validoFino == null) {
            throw new IllegalArgumentException("La validita del preventivo e obbligatoria");
        }
    }

    public boolean isScadutoAl(OffsetDateTime istante) {
        return istante.isAfter(validoFino);
    }
}