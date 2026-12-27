package it.cinecore.eventi.service;

import it.cinecore.eventi.entity.ClienteAziendale;
import it.cinecore.eventi.entity.PrenotazioneEvento;
import it.cinecore.eventi.entity.Preventivo;
import it.cinecore.eventi.entity.ServizioAccessorio;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.EnumSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CalcolatorePreventivoTest {

    private static final OffsetDateTime ADESSO = OffsetDateTime.parse("2027-01-10T10:00:00+01:00");
    private static final OffsetDateTime INIZIO = ADESSO.plusDays(20).withHour(9);
    private static final OffsetDateTime OPZIONE_LUNGA = ADESSO.plusDays(10);

    private final CalcolatorePreventivo calcolatore = new CalcolatorePreventivo();

    private static PrenotazioneEvento richiesta(int partecipanti, Duration durata, Set<ServizioAccessorio> servizi) {
        return PrenotazioneEvento.nuovaRichiesta(
                new ClienteAziendale("Acme Srl", "salvatore@acme.it"),
                INIZIO, INIZIO.plus(durata), partecipanti, servizi, ADESSO);
    }

    @Test
    @DisplayName("Caso della US2: 300 persone, 3h30, sala da 320 posti, tutti i servizi")
    void casoUserStory2() {
        PrenotazioneEvento p = richiesta(300, Duration.ofMinutes(210),
                EnumSet.of(ServizioAccessorio.SUPPORTO_TECNICO, ServizioAccessorio.COFFEE_BREAK));

        Preventivo preventivo = calcolatore.calcola(p, 320, OPZIONE_LUNGA, ADESSO);

        assertThat(preventivo.totaleCentesimi()).isEqualTo(330_000L);
        assertThat(preventivo.accontoCentesimi()).isEqualTo(99_000L);
    }

    @Test
    @DisplayName("La tariffa oraria dipende dalla fascia di capienza della sala")
    void fasceDiCapienza() {
        PrenotazioneEvento unOra = richiesta(50, Duration.ofHours(1), Set.of());

        assertThat(calcolatore.calcola(unOra, 100, OPZIONE_LUNGA, ADESSO).totaleCentesimi()).isEqualTo(15_000L);
        assertThat(calcolatore.calcola(unOra, 101, OPZIONE_LUNGA, ADESSO).totaleCentesimi()).isEqualTo(25_000L);
        assertThat(calcolatore.calcola(unOra, 200, OPZIONE_LUNGA, ADESSO).totaleCentesimi()).isEqualTo(25_000L);
        assertThat(calcolatore.calcola(unOra, 201, OPZIONE_LUNGA, ADESSO).totaleCentesimi()).isEqualTo(40_000L);
    }

    @Test
    @DisplayName("Ogni ora iniziata si paga intera")
    void oreArrotondatePerEccesso() {
        PrenotazioneEvento dueOreEUnMinuto = richiesta(50, Duration.ofMinutes(121), Set.of());

        Preventivo preventivo = calcolatore.calcola(dueOreEUnMinuto, 100, OPZIONE_LUNGA, ADESSO);

        assertThat(preventivo.totaleCentesimi()).isEqualTo(3 * 15_000L);
    }

    @Test
    @DisplayName("Il supporto tecnico costa una cifra fissa, il coffee break si paga a persona")
    void serviziAccessori() {
        Duration unOra = Duration.ofHours(1);
        PrenotazioneEvento conSupporto = richiesta(80, unOra, EnumSet.of(ServizioAccessorio.SUPPORTO_TECNICO));
        PrenotazioneEvento conCoffeeBreak = richiesta(80, unOra, EnumSet.of(ServizioAccessorio.COFFEE_BREAK));

        assertThat(calcolatore.calcola(conSupporto, 100, OPZIONE_LUNGA, ADESSO).totaleCentesimi())
                .isEqualTo(15_000L + 20_000L);
        assertThat(calcolatore.calcola(conCoffeeBreak, 100, OPZIONE_LUNGA, ADESSO).totaleCentesimi())
                .isEqualTo(15_000L + 80 * 500L);
    }

    @Test
    @DisplayName("Il preventivo vale 7 giorni se l'opzione sulla sala dura di piu")
    void validitaDiSetteGiorni() {
        PrenotazioneEvento p = richiesta(50, Duration.ofHours(1), Set.of());

        Preventivo preventivo = calcolatore.calcola(p, 100, ADESSO.plusDays(10), ADESSO);

        assertThat(preventivo.validoFino()).isEqualTo(ADESSO.plusDays(7));
    }

    @Test
    @DisplayName("Il preventivo non vale oltre la scadenza dell'opzione sulla sala")
    void validitaLimitataDallOpzione() {
        PrenotazioneEvento p = richiesta(50, Duration.ofHours(1), Set.of());
        OffsetDateTime opzioneBreve = ADESSO.plusDays(3);

        Preventivo preventivo = calcolatore.calcola(p, 100, opzioneBreve, ADESSO);

        assertThat(preventivo.validoFino()).isEqualTo(opzioneBreve);
    }

    @Test
    @DisplayName("Una sala troppo piccola per i partecipanti non si puo quotare")
    void salaTroppoPiccola() {
        PrenotazioneEvento p = richiesta(300, Duration.ofHours(1), Set.of());

        assertThatThrownBy(() -> calcolatore.calcola(p, 250, OPZIONE_LUNGA, ADESSO))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Non si quota una sala la cui opzione e gia scaduta")
    void opzioneGiaScaduta() {
        PrenotazioneEvento p = richiesta(50, Duration.ofHours(1), Set.of());

        assertThatThrownBy(() -> calcolatore.calcola(p, 100, ADESSO.minusMinutes(1), ADESSO))
                .isInstanceOf(IllegalArgumentException.class);
    }
}