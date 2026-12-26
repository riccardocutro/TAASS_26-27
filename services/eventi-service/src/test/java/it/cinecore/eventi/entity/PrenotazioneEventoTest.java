package it.cinecore.eventi.entity;

import it.cinecore.eventi.exception.AnticipoInsufficienteException;
import it.cinecore.eventi.exception.PreventivoScadutoException;
import it.cinecore.eventi.exception.RichiestaNonValidaException;
import it.cinecore.eventi.exception.TransizioneStatoNonValidaException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PrenotazioneEventoTest {

    private static final OffsetDateTime ADESSO = OffsetDateTime.parse("2027-01-10T10:00:00+01:00");
    private static final ClienteAziendale CLIENTE = new ClienteAziendale("Acme Srl", "salvatore@acme.it");
    private static final OffsetDateTime INIZIO = ADESSO.plusDays(20).withHour(9);
    private static final OffsetDateTime FINE = INIZIO.plusHours(4);
    private static final OffsetDateTime SCADENZA_OPZIONE = ADESSO.plusDays(3);

    private static PrenotazioneEvento richiestaValida() {
        return PrenotazioneEvento.nuovaRichiesta(CLIENTE, INIZIO, FINE, 300,
                EnumSet.of(ServizioAccessorio.SUPPORTO_TECNICO, ServizioAccessorio.COFFEE_BREAK), ADESSO);
    }

    private static Preventivo preventivoValido() {
        return new Preventivo(330_000L, 99_000L, SCADENZA_OPZIONE);
    }

    private static PrenotazioneEvento conPreventivoEmesso() {
        PrenotazioneEvento p = richiestaValida();
        p.emettiPreventivo(UUID.randomUUID(), UUID.randomUUID(), SCADENZA_OPZIONE, preventivoValido());
        return p;
    }

    private static PrenotazioneEvento conAccontoPagato() {
        PrenotazioneEvento p = conPreventivoEmesso();
        p.registraAcconto(ADESSO.plusDays(1));
        return p;
    }

    @Test
    @DisplayName("Una richiesta valida nasce in stato RICHIESTA con i dati forniti")
    void nuovaRichiestaValida() {
        PrenotazioneEvento p = richiestaValida();

        assertThat(p.getId()).isNotNull();
        assertThat(p.getStato()).isEqualTo(StatoPrenotazione.RICHIESTA);
        assertThat(p.getCliente()).isEqualTo(CLIENTE);
        assertThat(p.getNumeroPartecipanti()).isEqualTo(300);
        assertThat(p.getServiziAccessori())
                .isEqualTo(EnumSet.of(ServizioAccessorio.SUPPORTO_TECNICO, ServizioAccessorio.COFFEE_BREAK));
        assertThat(p.getPreventivo()).isNull();
        assertThat(p.getCreataIl()).isEqualTo(ADESSO);
    }

    @Test
    @DisplayName("Un evento esattamente 14 giorni dopo la richiesta e ammesso")
    void anticipoDiEsattamente14GiorniAmmesso() {
        OffsetDateTime inizio = ADESSO.plusDays(14);

        PrenotazioneEvento p = PrenotazioneEvento.nuovaRichiesta(
                CLIENTE, inizio, inizio.plusHours(2), 50, Set.of(), ADESSO);

        assertThat(p.getStato()).isEqualTo(StatoPrenotazione.RICHIESTA);
    }

    @Test
    @DisplayName("Un evento con meno di 14 giorni di anticipo viene rifiutato")
    void anticipoInsufficiente() {
        OffsetDateTime inizio = ADESSO.plusDays(13);

        assertThatThrownBy(() -> PrenotazioneEvento.nuovaRichiesta(
                CLIENTE, inizio, inizio.plusHours(2), 50, Set.of(), ADESSO))
                .isInstanceOf(AnticipoInsufficienteException.class);
    }

    @Test
    @DisplayName("La fine dell'evento deve essere successiva all'inizio")
    void fineNonSuccessivaAllInizio() {
        assertThatThrownBy(() -> PrenotazioneEvento.nuovaRichiesta(
                CLIENTE, INIZIO, INIZIO, 50, Set.of(), ADESSO))
                .isInstanceOf(RichiestaNonValidaException.class);
    }

    @Test
    @DisplayName("Serve almeno un partecipante")
    void nessunPartecipante() {
        assertThatThrownBy(() -> PrenotazioneEvento.nuovaRichiesta(
                CLIENTE, INIZIO, FINE, 0, Set.of(), ADESSO))
                .isInstanceOf(RichiestaNonValidaException.class);
    }

    @Test
    @DisplayName("I servizi accessori non si possono modificare dall'esterno")
    void serviziAccessoriNonModificabili() {
        PrenotazioneEvento p = richiestaValida();

        assertThatThrownBy(() -> p.getServiziAccessori().clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("Emettere il preventivo registra sala, opzione e preventivo")
    void emettiPreventivo() {
        PrenotazioneEvento p = richiestaValida();
        UUID salaId = UUID.randomUUID();
        UUID allocazioneId = UUID.randomUUID();

        p.emettiPreventivo(salaId, allocazioneId, SCADENZA_OPZIONE, preventivoValido());

        assertThat(p.getStato()).isEqualTo(StatoPrenotazione.PREVENTIVO_EMESSO);
        assertThat(p.getSalaId()).isEqualTo(salaId);
        assertThat(p.getAllocazioneId()).isEqualTo(allocazioneId);
        assertThat(p.getScadenzaOpzione()).isEqualTo(SCADENZA_OPZIONE);
        assertThat(p.getPreventivo()).isEqualTo(preventivoValido());
    }

    @Test
    @DisplayName("Un preventivo che scade dopo l'opzione sulla sala viene rifiutato")
    void preventivoOltreScadenzaOpzione() {
        PrenotazioneEvento p = richiestaValida();
        Preventivo troppoLungo = new Preventivo(330_000L, 99_000L, SCADENZA_OPZIONE.plusDays(1));

        assertThatThrownBy(() -> p.emettiPreventivo(
                UUID.randomUUID(), UUID.randomUUID(), SCADENZA_OPZIONE, troppoLungo))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(p.getStato()).isEqualTo(StatoPrenotazione.RICHIESTA);
    }

    @Test
    @DisplayName("Percorso completo: preventivo, acconto, conferma")
    void percorsoFinoAllaConferma() {
        PrenotazioneEvento p = conAccontoPagato();
        assertThat(p.getStato()).isEqualTo(StatoPrenotazione.ACCONTO_PAGATO);

        p.conferma();

        assertThat(p.getStato()).isEqualTo(StatoPrenotazione.CONFERMATA);
        assertThat(p.getStato().isFinale()).isTrue();
    }

    @Test
    @DisplayName("Non si puo pagare l'acconto di un preventivo scaduto")
    void accontoSuPreventivoScaduto() {
        PrenotazioneEvento p = conPreventivoEmesso();

        assertThatThrownBy(() -> p.registraAcconto(SCADENZA_OPZIONE.plusMinutes(1)))
                .isInstanceOf(PreventivoScadutoException.class);
        assertThat(p.getStato()).isEqualTo(StatoPrenotazione.PREVENTIVO_EMESSO);
    }

    @Test
    @DisplayName("Se la conferma della sala fallisce, la prenotazione si annulla")
    void annullaDopoAcconto() {
        PrenotazioneEvento p = conAccontoPagato();

        p.annulla();

        assertThat(p.getStato()).isEqualTo(StatoPrenotazione.ANNULLATA);
    }

    @Test
    @DisplayName("L'organizzatore puo rifiutare il preventivo")
    void rifiuta() {
        PrenotazioneEvento p = conPreventivoEmesso();

        p.rifiuta();

        assertThat(p.getStato()).isEqualTo(StatoPrenotazione.RIFIUTATA);
    }

    @Test
    @DisplayName("Un preventivo non accettato in tempo scade")
    void scadi() {
        PrenotazioneEvento p = conPreventivoEmesso();

        p.scadi();

        assertThat(p.getStato()).isEqualTo(StatoPrenotazione.SCADUTA);
    }

    @Test
    @DisplayName("Senza sale adatte la richiesta si chiude come NON_DISPONIBILE")
    void segnaNonDisponibile() {
        PrenotazioneEvento p = richiestaValida();

        p.segnaNonDisponibile();

        assertThat(p.getStato()).isEqualTo(StatoPrenotazione.NON_DISPONIBILE);
    }

    @Test
    @DisplayName("Non si puo confermare una prenotazione senza acconto")
    void confermaSenzaAcconto() {
        PrenotazioneEvento p = richiestaValida();

        assertThatThrownBy(p::conferma)
                .isInstanceOf(TransizioneStatoNonValidaException.class);
        assertThat(p.getStato()).isEqualTo(StatoPrenotazione.RICHIESTA);
    }

    @Test
    @DisplayName("Non si puo pagare l'acconto dopo aver rifiutato il preventivo")
    void accontoDopoRifiuto() {
        PrenotazioneEvento p = conPreventivoEmesso();
        p.rifiuta();

        assertThatThrownBy(() -> p.registraAcconto(ADESSO.plusDays(1)))
                .isInstanceOf(TransizioneStatoNonValidaException.class);
        assertThat(p.getStato()).isEqualTo(StatoPrenotazione.RIFIUTATA);
    }

    @Test
    @DisplayName("Una prenotazione confermata non si puo annullare con annulla()")
    void annullaDopoConferma() {
        PrenotazioneEvento p = conAccontoPagato();
        p.conferma();

        assertThatThrownBy(p::annulla)
                .isInstanceOf(TransizioneStatoNonValidaException.class);
        assertThat(p.getStato()).isEqualTo(StatoPrenotazione.CONFERMATA);
    }

    @Test
    @DisplayName("Confermare due volte non ha effetti e non da errore")
    void confermaRipetuta() {
        PrenotazioneEvento p = conAccontoPagato();

        p.conferma();
        p.conferma();

        assertThat(p.getStato()).isEqualTo(StatoPrenotazione.CONFERMATA);
    }

    @Test
    @DisplayName("Rifiutare due volte non ha effetti e non da errore")
    void rifiutoRipetuto() {
        PrenotazioneEvento p = conPreventivoEmesso();

        p.rifiuta();
        p.rifiuta();

        assertThat(p.getStato()).isEqualTo(StatoPrenotazione.RIFIUTATA);
    }
}