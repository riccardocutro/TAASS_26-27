package it.cinecore.biglietteria.repository;

import it.cinecore.biglietteria.entity.OrdineBiglietto;
import it.cinecore.biglietteria.entity.StatoOrdine;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class OrdineBigliettoRepositoryTest {

    @Autowired
    private OrdineBigliettoRepository repository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void salvaERicaricaOrdineConBiglietti() {
        UUID userId = UUID.randomUUID();
        UUID spettacoloId = UUID.randomUUID();
        UUID postoId = UUID.randomUUID();
        String idempotencyKey = "test-key-" + UUID.randomUUID();
        OffsetDateTime adesso = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
        OrdineBiglietto ordine = OrdineBiglietto.nuovoOrdine(
                userId, spettacoloId, idempotencyKey, 950, adesso
        );
        ordine.aggiungiBiglietto(postoId, "A1", 950);

        repository.save(ordine);
        entityManager.flush();
        entityManager.clear();

        OrdineBiglietto riletto = repository.findByIdempotencyKey(idempotencyKey).orElseThrow();

        assertThat(riletto.getStato()).isEqualTo(StatoOrdine.IN_ATTESA_PAGAMENTO);
        assertThat(riletto.getTotaleCentesimi()).isEqualTo(950);
        assertThat(riletto.getCreatoIl()).isAtSameInstantAs(adesso);
        assertThat(riletto.getVersion()).isNotNull();
        assertThat(riletto.getBiglietti()).hasSize(1);
        assertThat(riletto.getBiglietti().getFirst().getCodicePosto()).isEqualTo("A1");
    }
}