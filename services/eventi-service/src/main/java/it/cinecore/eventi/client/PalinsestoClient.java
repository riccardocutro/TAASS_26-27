package it.cinecore.eventi.client;

import it.cinecore.eventi.exception.ConfermaSalaFallitaException;
import it.cinecore.eventi.exception.PalinsestoNonDisponibileException;
import it.cinecore.eventi.exception.SalaNonDisponibileException;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Cio che eventi-service chiede a palinsesto-service (contratto palinsesto-internal 0.2.0).
 *
 * L'interfaccia parla il linguaggio di Eventi, non quello di HTTP: niente URL, header
 * o codici di stato. Chi la usa non sa se dall'altra parte c'e il Palinsesto vero
 * (RestClient) o una versione finta per lo sviluppo.
 *
 * Errori:
 * - le eccezioni di dominio (SalaNonDisponibile, ConfermaSalaFallita) sono risposte
 *   negative del Palinsesto: riprovare non cambia l'esito;
 * - PalinsestoNonDisponibileException e un problema tecnico (timeout, servizio spento,
 *   errore 5xx): l'esito e ignoto e l'operazione si puo ripetere, perche ogni chiamata
 *   e idempotente.
 */
public interface PalinsestoClient {

    List<SalaDisponibile> saleDisponibili(OffsetDateTime inizio, OffsetDateTime fine, int capienzaMin);

    OpzioneSala opzionaSala(UUID eventoId, UUID salaId, OffsetDateTime inizio,
                            OffsetDateTime fine, int numeroPartecipanti);

    void confermaAllocazione(UUID allocazioneId);

    void rilasciaAllocazione(UUID allocazioneId);
}