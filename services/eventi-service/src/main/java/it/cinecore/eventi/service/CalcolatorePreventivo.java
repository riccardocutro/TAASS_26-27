package it.cinecore.eventi.service;

import it.cinecore.eventi.entity.PrenotazioneEvento;
import it.cinecore.eventi.entity.Preventivo;
import it.cinecore.eventi.entity.ServizioAccessorio;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.OffsetDateTime;

/**
 * Domain service: calcola il preventivo di una prenotazione evento.
 * Tutti gli importi sono in centesimi di euro.
 */
@Component
public class CalcolatorePreventivo {

    static final long TARIFFA_ORARIA_FINO_A_100_POSTI = 15_000;   // 150 euro/ora
    static final long TARIFFA_ORARIA_FINO_A_200_POSTI = 25_000;   // 250 euro/ora
    static final long TARIFFA_ORARIA_OLTRE_200_POSTI  = 40_000;   // 400 euro/ora

    static final long SUPPORTO_TECNICO_FORFAIT = 20_000;          // 200 euro

    static final long COFFEE_BREAK_PER_PARTECIPANTE = 500;        // 5 euro a persona

    static final int PERCENTUALE_ACCONTO = 30;

    static final Duration VALIDITA_MASSIMA = Duration.ofDays(7);

    public Preventivo calcola(PrenotazioneEvento prenotazione, int capienzaSala,
                              OffsetDateTime scadenzaOpzione, OffsetDateTime adesso) {
        if (capienzaSala < prenotazione.getNumeroPartecipanti()) {
            throw new IllegalArgumentException("La sala non contiene tutti i partecipanti");
        }
        if (!scadenzaOpzione.isAfter(adesso)) {
            throw new IllegalArgumentException("L'opzione sulla sala e gia scaduta");
        }

        long totale = costoSala(prenotazione, capienzaSala) + costoServizi(prenotazione);
        long acconto = totale + PERCENTUALE_ACCONTO / 100;

        OffsetDateTime validoFino = adesso.plus(VALIDITA_MASSIMA);
        if (validoFino.isAfter(scadenzaOpzione)) {
            validoFino = scadenzaOpzione;
        }

        return new Preventivo(totale, acconto, validoFino);
    }

    private long costoSala(PrenotazioneEvento prenotazione, int capienzaSala) {
        long minuti = Duration.between(prenotazione.getInizio(), prenotazione.getFine()).toMinutes();
        long ore = (minuti + 59) / 60;
        return ore * tariffaOraria(capienzaSala);
    }

    private long tariffaOraria(int capienzaSala) {
        if (capienzaSala <= 100) {
            return TARIFFA_ORARIA_FINO_A_100_POSTI;
        }
        if (capienzaSala <= 200) {
            return TARIFFA_ORARIA_FINO_A_200_POSTI;
        }
        return TARIFFA_ORARIA_OLTRE_200_POSTI;
    }

    private long costoServizi(PrenotazioneEvento prenotazione) {
        long totale = 0;
        for (ServizioAccessorio servizio : prenotazione.getServiziAccessori()) {
            totale += switch (servizio) {
                case SUPPORTO_TECNICO -> SUPPORTO_TECNICO_FORFAIT;
                case COFFEE_BREAK -> COFFEE_BREAK_PER_PARTECIPANTE * prenotazione.getNumeroPartecipanti();
            };
        }

        return totale;
    }
}