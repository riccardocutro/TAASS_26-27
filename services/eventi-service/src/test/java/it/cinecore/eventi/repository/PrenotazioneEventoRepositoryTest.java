package it.cinecore.eventi.repository;

import it.cinecore.eventi.entity.ClienteAziendale;
import it.cinecore.eventi.entity.PrenotazioneEvento;
import it.cinecore.eventi.entity.Preventivo;
import it.cinecore.eventi.entity.ServizioAccessorio;
import it.cinecore.eventi.entity.StatoPrenotazione;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

import java.time.OffsetDateTime;
import java.util.EnumSet;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class PrenotazioneEventoRepositoryTest {

    private static final OffsetDateTime ADESSO = OffsetDateTime.parse("2027-01-10T10:00:00+01:00");
    private static final OffsetDateTime INIZIO = ADESSO.plusDays(20).withHour(9);
    private static final OffsetDateTime FINE = INIZIO.plusHours(4);
    private static final OffsetDateTime SCADENZA_OPZIONE = ADESSO.plusDays(3);

    @Autowired
    private PrenotazioneEventoRepository repository;

    @Autowired
    private EntityManager entityManager;

    private static PrenotazioneEvento nuovaRichiesta() {
        return PrenotazioneEvento.nuovaRichiesta(
                new ClienteAziendale("Acme Srl", "salvatore@acme.it"),
                INIZIO, FINE, 300,
                EnumSet.of(ServizioAccessorio.SUPPORTO_TECNICO, ServizioAccessorio.COFFEE_BREAK),
                ADESSO);
    }

    private PrenotazioneEvento salvaERileggi(PrenotazioneEvento prenotazione) {
        repository.saveAndFlush(prenotazione);
        entityManager.clear();
        return repository.findById(prenotazione.getId()).orElseThrow();
    }

    @Test
    @DisplayName("Una richiesta appena creata si salva e si rilegge con tutti i dati")
    void salvaERileggiRichiesta() {
        PrenotazioneEvento originale = nuovaRichiesta();

        PrenotazioneEvento riletta = salvaERileggi(originale);

        assertThat(riletta).isNotSameAs(originale);
        assertThat(riletta.getId()).isEqualTo(originale.getId());
        assertThat(riletta.getStato()).isEqualTo(StatoPrenotazione.RICHIESTA);
        assertThat(riletta.getCliente()).isEqualTo(new ClienteAziendale("Acme Srl", "salvatore@acme.it"));
        assertThat(riletta.getNumeroPartecipanti()).isEqualTo(300);
        assertThat(riletta.getServiziAccessori())
                .isEqualTo(EnumSet.of(ServizioAccessorio.SUPPORTO_TECNICO, ServizioAccessorio.COFFEE_BREAK));
        assertThat(riletta.getInizio()).isAtSameInstantAs(INIZIO);
        assertThat(riletta.getFine()).isAtSameInstantAs(FINE);
        assertThat(riletta.getCreataIl()).isAtSameInstantAs(ADESSO);
        assertThat(riletta.getPreventivo()).isNull();
        assertThat(riletta.getVersion()).isEqualTo(0L);
    }

    @Test
    @DisplayName("Sala, opzione e preventivo si salvano insieme alla prenotazione")
    void salvaERileggiConPreventivo() {
        PrenotazioneEvento originale = nuovaRichiesta();
        UUID salaId = UUID.randomUUID();
        UUID allocazioneId = UUID.randomUUID();
        originale.emettiPreventivo(salaId, allocazioneId, SCADENZA_OPZIONE,
                new Preventivo(330_000L, 99_000L, SCADENZA_OPZIONE));

        PrenotazioneEvento riletta = salvaERileggi(originale);

        assertThat(riletta.getStato()).isEqualTo(StatoPrenotazione.PREVENTIVO_EMESSO);
        assertThat(riletta.getSalaId()).isEqualTo(salaId);
        assertThat(riletta.getAllocazioneId()).isEqualTo(allocazioneId);
        assertThat(riletta.getScadenzaOpzione()).isAtSameInstantAs(SCADENZA_OPZIONE);
        assertThat(riletta.getPreventivo()).isNotNull();
        assertThat(riletta.getPreventivo().totaleCentesimi()).isEqualTo(330_000L);
        assertThat(riletta.getPreventivo().accontoCentesimi()).isEqualTo(99_000L);
        assertThat(riletta.getPreventivo().validoFino()).isAtSameInstantAs(SCADENZA_OPZIONE);
    }

    @Test
    @DisplayName("Un cambio di stato salvato incrementa la versione (optimistic locking)")
    void cambioDiStatoIncrementaLaVersione() {
        PrenotazioneEvento originale = nuovaRichiesta();
        originale.emettiPreventivo(UUID.randomUUID(), UUID.randomUUID(), SCADENZA_OPZIONE,
                new Preventivo(330_000L, 99_000L, SCADENZA_OPZIONE));
        PrenotazioneEvento riletta = salvaERileggi(originale);
        assertThat(riletta.getVersion()).isEqualTo(0L);

        riletta.registraAcconto(ADESSO.plusDays(1));
        PrenotazioneEvento dopoAcconto = salvaERileggi(riletta);

        assertThat(dopoAcconto.getStato()).isEqualTo(StatoPrenotazione.ACCONTO_PAGATO);
        assertThat(dopoAcconto.getVersion()).isEqualTo(1L);
    }
}