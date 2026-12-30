package it.cinecore.palinsesto.integration;

import it.cinecore.palinsesto.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import tools.jackson.databind.JsonNode;

import java.net.http.HttpResponse;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AllocazioneSalaIntegrationTest extends AbstractIntegrationTest {

    private static final Instant INIZIO = Instant.parse("2027-04-10T20:00:00Z");
    private static final Instant FINE = Instant.parse("2027-04-10T22:45:00Z");

    @BeforeEach
    void setupCinema() {
        seedSalaEPosti(SALA_1_ID, "Sala 1", 12, 10); // A..L x 1..10 (120)
        seedSalaEPosti(SALA_2_ID, "Sala 2", 8, 10);  // A..H x 1..10 (80)
        seedSpettacolo(SPETTACOLO_1_ID, SALA_1_ID, "Dune: Parte Due", INIZIO, FINE, "PROGRAMMATO", 950);
    }

    private String bodyAlloc(UUID eventoId, UUID salaId, Instant inizio, Instant fine, int partecipanti) {
        return """
                {"eventoId":"%s","salaId":"%s","inizio":"%s","fine":"%s","numeroPartecipanti":%d}
                """.formatted(eventoId, salaId, inizio, fine, partecipanti);
    }

    private String bodyBlocco(UUID userId, UUID posto) {
        return "{\"userId\":\"" + userId + "\",\"postiIds\":[\"" + posto + "\"]}";
    }

    @Test
    void disponibilita_bordoSemiAperto_validazioni_eRilascio() {
        HttpResponse<String> disp = get("/sale/disponibili?inizio=" + INIZIO + "&fine=" + FINE);
        assertThat(disp.statusCode()).isEqualTo(200);
        JsonNode arr = readJson(disp);
        assertThat(arr.size()).isEqualTo(2);
        assertThat(arr.get(0).get("salaId").asText()).isEqualTo(SALA_2_ID.toString());
        assertThat(arr.get(0).get("richiedeRiallocazione").asBoolean()).isFalse();
        assertThat(arr.get(1).get("salaId").asText()).isEqualTo(SALA_1_ID.toString());
        assertThat(arr.get(1).get("richiedeRiallocazione").asBoolean()).isTrue();

        assertThat(get("/sale/disponibili?inizio=" + FINE + "&fine=" + INIZIO).statusCode()).isEqualTo(400);
        assertThat(get("/sale/disponibili?inizio=" + INIZIO).statusCode()).isEqualTo(400);
        assertThat(readJson(get("/sale/disponibili?inizio=" + INIZIO + "&fine=" + FINE + "&capienzaMin=100")).size()).isEqualTo(1);

        // 404 / 400 base
        UUID ev = UUID.randomUUID();
        assertThat(post("/allocazioni-sala", UUID.randomUUID().toString(), bodyAlloc(ev, UUID.randomUUID(), INIZIO, FINE, 20)).statusCode()).isEqualTo(404);
        assertThat(post("/allocazioni-sala", "non-uuid", bodyAlloc(ev, SALA_1_ID, INIZIO, FINE, 20)).statusCode()).isEqualTo(400);
        assertThat(post("/allocazioni-sala", UUID.randomUUID().toString(), bodyAlloc(ev, SALA_1_ID, INIZIO, FINE, 0)).statusCode()).isEqualTo(400);
        assertThat(post("/allocazioni-sala", UUID.randomUUID().toString(), bodyAlloc(ev, SALA_1_ID, INIZIO, FINE, 999)).statusCode()).isEqualTo(409);
        assertThat(put("/allocazioni-sala/" + UUID.randomUUID() + "/conferma").statusCode()).isEqualTo(404);
        assertThat(delete("/allocazioni-sala/" + UUID.randomUUID()).statusCode()).isEqualTo(404);

        // Slot adiacente [FINE, FINE+1h) non va in conflitto + doppio DELETE + ri-opzione
        String key = UUID.randomUUID().toString();
        String bAdj = bodyAlloc(ev, SALA_1_ID, FINE, FINE.plusSeconds(3600), 30);
        HttpResponse<String> created = post("/allocazioni-sala", key, bAdj);
        assertThat(created.statusCode()).isEqualTo(201);
        UUID allocId = UUID.fromString(readJson(created).get("allocazioneId").asText());

        // Idempotenza uguale -> 201 | payload diverso -> 409
        assertThat(readJson(post("/allocazioni-sala", key, bAdj)).get("allocazioneId").asText()).isEqualTo(allocId.toString());
        assertThat(post("/allocazioni-sala", key, bodyAlloc(ev, SALA_1_ID, FINE, FINE.plusSeconds(3600), 40)).statusCode()).isEqualTo(409);

        assertThat(delete("/allocazioni-sala/" + allocId).statusCode()).isEqualTo(204);
        assertThat(delete("/allocazioni-sala/" + allocId).statusCode()).isEqualTo(204);
        assertThat(put("/allocazioni-sala/" + allocId + "/conferma").statusCode()).isEqualTo(409);
        assertThat(post("/allocazioni-sala", UUID.randomUUID().toString(), bAdj).statusCode()).isEqualTo(201);
    }

    @Test
    void conferma_rimappaPostiVenduti_eIgnoraBloccoScaduto() {
        UUID a1Sala1 = postoId(SALA_1_ID, "A", 1);
        UUID k5Sala1 = postoId(SALA_1_ID, "K", 5);

        UUID bloccoVenduto = UUID.fromString(readJson(
                post("/spettacoli/" + SPETTACOLO_1_ID + "/blocchi-posti", UUID.randomUUID().toString(), bodyBlocco(USER_1_ID, a1Sala1))
        ).get("bloccoId").asText());
        assertThat(put("/blocchi-posti/" + bloccoVenduto + "/conferma").statusCode()).isEqualTo(200);

        UUID bloccoScaduto = UUID.fromString(readJson(
                post("/spettacoli/" + SPETTACOLO_1_ID + "/blocchi-posti", UUID.randomUUID().toString(), bodyBlocco(USER_2_ID, k5Sala1))
        ).get("bloccoId").asText());
        scadiBloccoViaSql(bloccoScaduto);

        UUID allocId = UUID.fromString(readJson(
                post("/allocazioni-sala", UUID.randomUUID().toString(), bodyAlloc(UUID.randomUUID(), SALA_1_ID, INIZIO, FINE, 50))
        ).get("allocazioneId").asText());

        HttpResponse<String> conf = put("/allocazioni-sala/" + allocId + "/conferma");
        assertThat(conf.statusCode()).isEqualTo(200);
        assertThat(readJson(conf).get("stato").asText()).isEqualTo("CONFERMATA");
        assertThat(put("/allocazioni-sala/" + allocId + "/conferma").statusCode()).isEqualTo(200);
        assertThat(delete("/allocazioni-sala/" + allocId).statusCode()).isEqualTo(409);

        // Lo spettacolo e passato in Sala 2 e A1 punta al nuovo postoId di Sala 2
        assertThat(readJson(get("/spettacoli/" + SPETTACOLO_1_ID)).get("salaId").asText()).isEqualTo(SALA_2_ID.toString());
        JsonNode posti = readJson(get("/spettacoli/" + SPETTACOLO_1_ID + "/posti")).get("posti");
        assertThat(posti.size()).isEqualTo(80);
        assertThat(posti.get(0).get("postoId").asText()).isEqualTo(postoId(SALA_2_ID, "A", 1).toString());
        assertThat(posti.get(0).get("stato").asText()).isEqualTo("VENDUTO");
    }

    @Test
    void conferma_riallocazioneImpossibile_409_rollbackCompleto() {
        UUID allocId = UUID.fromString(readJson(
                post("/allocazioni-sala", UUID.randomUUID().toString(), bodyAlloc(UUID.randomUUID(), SALA_1_ID, INIZIO, FINE, 50))
        ).get("allocazioneId").asText());

        // Nel frattempo viene venduto K3 (assente in Sala 2)
        UUID k3 = postoId(SALA_1_ID, "K", 3);
        UUID bloccoK3 = UUID.fromString(readJson(
                post("/spettacoli/" + SPETTACOLO_1_ID + "/blocchi-posti", UUID.randomUUID().toString(), bodyBlocco(USER_1_ID, k3))
        ).get("bloccoId").asText());
        assertThat(put("/blocchi-posti/" + bloccoK3 + "/conferma").statusCode()).isEqualTo(200);

        assertThat(put("/allocazioni-sala/" + allocId + "/conferma").statusCode()).isEqualTo(409);

        String statoAlloc = jdbcClient.sql("SELECT stato FROM allocazioni_sala WHERE id = :id")
                .param("id", allocId).query(String.class).single();
        UUID salaSpettacolo = jdbcClient.sql("SELECT sala_id FROM spettacoli WHERE id = :id")
                .param("id", SPETTACOLO_1_ID).query(UUID.class).single();
        UUID postoDettaglio = jdbcClient.sql("SELECT posto_id FROM blocchi_posti_dettagli WHERE blocco_id = :id")
                .param("id", bloccoK3).query(UUID.class).single();

        assertThat(statoAlloc).isEqualTo("OPZIONATA");
        assertThat(salaSpettacolo).isEqualTo(SALA_1_ID);
        assertThat(postoDettaglio).isEqualTo(k3);
    }

    @Test
    void confermaAllocazioneScaduta_409_maCommitStatoScaduta() {
        UUID allocId = UUID.fromString(readJson(
                post("/allocazioni-sala", UUID.randomUUID().toString(), bodyAlloc(UUID.randomUUID(), SALA_1_ID, INIZIO, FINE, 50))
        ).get("allocazioneId").asText());

        scadiAllocazioneViaSql(allocId);

        HttpResponse<String> res = put("/allocazioni-sala/" + allocId + "/conferma");
        assertThat(res.statusCode()).isEqualTo(409);

        String stato = jdbcClient.sql("SELECT stato FROM allocazioni_sala WHERE id = :id")
                .param("id", allocId).query(String.class).single();
        assertThat(stato).isEqualTo("SCADUTA");
    }

    @Test
    void concorrenza_sovrapposizioneSala_un201eUn409() throws Exception {
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        String b1 = bodyAlloc(UUID.randomUUID(), SALA_1_ID, INIZIO, FINE, 40);
        String b2 = bodyAlloc(UUID.randomUUID(), SALA_1_ID, INIZIO.plusSeconds(1800), FINE.plusSeconds(1800), 40);

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<Integer> f1 = pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return post("/allocazioni-sala", UUID.randomUUID().toString(), b1).statusCode();
            });
            Future<Integer> f2 = pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return post("/allocazioni-sala", UUID.randomUUID().toString(), b2).statusCode();
            });
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            List<Integer> codes = List.of(f1.get(10, TimeUnit.SECONDS), f2.get(10, TimeUnit.SECONDS));
            assertThat(codes).containsExactlyInAnyOrder(201, 409);
        }
    }

    @Test
    void vincoloPostgresExclude_rifiutaSovrapposizioneCon23P01() {
        Instant now = nowMicros();
        jdbcClient.sql("""
                INSERT INTO allocazioni_sala
                    (id, evento_id, sala_id, idempotency_key, inizio, fine, numero_partecipanti, stato, creata_il, scade_il)
                VALUES
                    (:id, :ev, :sala, :key, :inizio, :fine, 20, 'OPZIONATA', :creata, :scade)
                """)
                .param("id", UUID.randomUUID()).param("ev", UUID.randomUUID()).param("sala", SALA_1_ID)
                .param("key", UUID.randomUUID()).param("inizio", toUtc(INIZIO)).param("fine", toUtc(FINE))
                .param("creata", toUtc(now)).param("scade", toUtc(now.plusSeconds(3600)))
                .update();

        assertThatThrownBy(() -> jdbcClient.sql("""
                INSERT INTO allocazioni_sala
                    (id, evento_id, sala_id, idempotency_key, inizio, fine, numero_partecipanti, stato, creata_il, scade_il)
                VALUES
                    (:id, :ev, :sala, :key, :inizio, :fine, 20, 'OPZIONATA', :creata, :scade)
                """)
                .param("id", UUID.randomUUID()).param("ev", UUID.randomUUID()).param("sala", SALA_1_ID)
                .param("key", UUID.randomUUID()).param("inizio", toUtc(INIZIO.plusSeconds(600))).param("fine", toUtc(FINE))
                .param("creata", toUtc(now)).param("scade", toUtc(now.plusSeconds(3600)))
                .update())
                .isInstanceOf(DataAccessException.class)
                .satisfies(ex -> {
                    boolean found23P01 = false;
                    Throwable c = ex;
                    while (c != null) {
                        if (c instanceof SQLException sqlEx && "23P01".equals(sqlEx.getSQLState())) {
                            found23P01 = true;
                            break;
                        }
                        c = c.getCause();
                    }
                    assertThat(found23P01).isTrue();
                });
    }

    @Test
    void crossSlice_bloccoSuK3VsConfermaAllocazione_nessunPostoOrfano() throws Exception {
        UUID k3 = postoId(SALA_1_ID, "K", 3);
        UUID allocId = UUID.fromString(readJson(
                post("/allocazioni-sala", UUID.randomUUID().toString(), bodyAlloc(UUID.randomUUID(), SALA_1_ID, INIZIO, FINE, 50))
        ).get("allocazioneId").asText());

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<Integer> bloccoRes = pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return post("/spettacoli/" + SPETTACOLO_1_ID + "/blocchi-posti", UUID.randomUUID().toString(), bodyBlocco(USER_1_ID, k3)).statusCode();
            });
            Future<Integer> confRes = pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return put("/allocazioni-sala/" + allocId + "/conferma").statusCode();
            });
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            int cBlocco = bloccoRes.get(10, TimeUnit.SECONDS);
            int cConf = confRes.get(10, TimeUnit.SECONDS);
            // O vince il blocco (201 + conferma 409) oppure la conferma (200 + blocco 400)
            assertThat(List.of(cBlocco, cConf)).isIn(List.of(201, 409), List.of(400, 200));
        }

        // Invariante assoluta garantita da lockSpettacoloForShare: zero posti attivi di un'altra sala
        Integer orfani = jdbcClient.sql("""
                SELECT COUNT(*)
                FROM blocchi_posti_dettagli d
                JOIN spettacoli s ON s.id = d.spettacolo_id
                JOIN posti p ON p.id = d.posto_id
                WHERE d.attivo = TRUE
                  AND p.sala_id <> s.sala_id
                """).query(Integer.class).single();
        assertThat(orfani).isZero();
    }
}

