package it.cinecore.palinsesto.integration;

import it.cinecore.palinsesto.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class BloccoPostiIntegrationTest extends AbstractIntegrationTest {

    @BeforeEach
    void setupCinema() {
        seedSalaEPosti(SALA_1_ID, "Sala 1", 12, 10);
        seedSalaEPosti(SALA_2_ID, "Sala 2", 8, 10);
        seedSpettacolo(
                SPETTACOLO_1_ID,
                SALA_1_ID,
                "Dune: Parte Due",
                Instant.parse("2027-03-10T20:00:00Z"),
                Instant.parse("2027-03-10T22:45:00Z"),
                "PROGRAMMATO",
                950
        );
    }

    private String bodyBlocco(UUID userId, UUID... posti) {
        StringBuilder ids = new StringBuilder();
        for (int i = 0; i < posti.length; i++) {
            if (i > 0) ids.append(',');
            ids.append('"').append(posti[i]).append('"');
        }
        return "{\"userId\":\"" + userId + "\",\"postiIds\":[" + ids + "]}";
    }

    @Test
    void mappaPosti_ordinamentoNumerico_e404() {
        HttpResponse<String> ok = get("/spettacoli/" + SPETTACOLO_1_ID + "/posti");
        assertThat(ok.statusCode()).isEqualTo(200);
        JsonNode json = readJson(ok);
        assertThat(json.get("spettacoloId").asText()).isEqualTo(SPETTACOLO_1_ID.toString());
        JsonNode posti = json.get("posti");
        assertThat(posti.size()).isEqualTo(120);
        assertThat(posti.get(0).get("codice").asText()).isEqualTo("A1");
        assertThat(posti.get(1).get("codice").asText()).isEqualTo("A2");
        assertThat(posti.get(9).get("codice").asText()).isEqualTo("A10");

        assertThat(get("/spettacoli/" + UUID.randomUUID() + "/posti").statusCode()).isEqualTo(404);
    }

    @Test
    void cicloStati_idempotenza_eValidazioni() {
        UUID a1 = postoId(SALA_1_ID, "A", 1);
        UUID a2 = postoId(SALA_1_ID, "A", 2);
        UUID key1 = UUID.randomUUID();

        // Header mancante / non UUID / duplicati / posto di altra sala -> 400
        assertThat(post("/spettacoli/" + SPETTACOLO_1_ID + "/blocchi-posti", null, bodyBlocco(USER_1_ID, a1)).statusCode()).isEqualTo(400);
        assertThat(post("/spettacoli/" + SPETTACOLO_1_ID + "/blocchi-posti", "non-uuid", bodyBlocco(USER_1_ID, a1)).statusCode()).isEqualTo(400);
        assertThat(post("/spettacoli/" + SPETTACOLO_1_ID + "/blocchi-posti", UUID.randomUUID().toString(), bodyBlocco(USER_1_ID, a1, a1)).statusCode()).isEqualTo(400);
        assertThat(post("/spettacoli/" + SPETTACOLO_1_ID + "/blocchi-posti", UUID.randomUUID().toString(), bodyBlocco(USER_1_ID, postoId(SALA_2_ID, "A", 1))).statusCode()).isEqualTo(400);

        // Creazione 201 senza userId nel JSON
        HttpResponse<String> created = post("/spettacoli/" + SPETTACOLO_1_ID + "/blocchi-posti", key1.toString(), bodyBlocco(USER_1_ID, a1));
        assertThat(created.statusCode()).isEqualTo(201);
        JsonNode bloccoJson = readJson(created);
        assertThat(bloccoJson.has("userId")).isFalse();
        assertThat(bloccoJson.get("stato").asText()).isEqualTo("ATTIVO");
        UUID bloccoId = UUID.fromString(bloccoJson.get("bloccoId").asText());

        // Retry idempotente -> stesso bloccoId (201) | payload diverso -> 409
        HttpResponse<String> retry = post("/spettacoli/" + SPETTACOLO_1_ID + "/blocchi-posti", key1.toString(), bodyBlocco(USER_1_ID, a1));
        assertThat(retry.statusCode()).isEqualTo(201);
        assertThat(readJson(retry).get("bloccoId").asText()).isEqualTo(bloccoId.toString());
        assertThat(post("/spettacoli/" + SPETTACOLO_1_ID + "/blocchi-posti", key1.toString(), bodyBlocco(USER_1_ID, a2)).statusCode()).isEqualTo(409);

        // Doppio conferma (200) | DELETE su confermato (409)
        assertThat(put("/blocchi-posti/" + bloccoId + "/conferma").statusCode()).isEqualTo(200);
        assertThat(put("/blocchi-posti/" + bloccoId + "/conferma").statusCode()).isEqualTo(200);
        assertThat(delete("/blocchi-posti/" + bloccoId).statusCode()).isEqualTo(409);

        // Rilascio su A2: doppio DELETE (204) -> conferma (409) -> ri-blocco (201)
        UUID blocco2 = UUID.fromString(readJson(
                post("/spettacoli/" + SPETTACOLO_1_ID + "/blocchi-posti", UUID.randomUUID().toString(), bodyBlocco(USER_1_ID, a2))
        ).get("bloccoId").asText());
        assertThat(delete("/blocchi-posti/" + blocco2).statusCode()).isEqualTo(204);
        assertThat(delete("/blocchi-posti/" + blocco2).statusCode()).isEqualTo(204);
        assertThat(put("/blocchi-posti/" + blocco2 + "/conferma").statusCode()).isEqualTo(409);
        assertThat(post("/spettacoli/" + SPETTACOLO_1_ID + "/blocchi-posti", UUID.randomUUID().toString(), bodyBlocco(USER_2_ID, a2)).statusCode()).isEqualTo(201);

        // Spettacolo CANCELLATO -> 409
        UUID cancellato = UUID.randomUUID();
        seedSpettacolo(cancellato, SALA_1_ID, "Annullato", Instant.parse("2027-03-11T20:00:00Z"), Instant.parse("2027-03-11T22:00:00Z"), "CANCELLATO", 900);
        assertThat(post("/spettacoli/" + cancellato + "/blocchi-posti", UUID.randomUUID().toString(), bodyBlocco(USER_1_ID, a1)).statusCode()).isEqualTo(409);
    }

    @Test
    void confermaBloccoScaduto_409_maCommitStatoScadutoEDisattivazioneDettagli() {
        UUID a3 = postoId(SALA_1_ID, "A", 3);
        UUID bloccoId = UUID.fromString(readJson(
                post("/spettacoli/" + SPETTACOLO_1_ID + "/blocchi-posti", UUID.randomUUID().toString(), bodyBlocco(USER_1_ID, a3))
        ).get("bloccoId").asText());

        scadiBloccoViaSql(bloccoId);

        // Solo PUT conferma, nessuna POST intermedia: verifica noRollbackFor
        HttpResponse<String> res = put("/blocchi-posti/" + bloccoId + "/conferma");
        assertThat(res.statusCode()).isEqualTo(409);

        String stato = jdbcClient.sql("SELECT stato FROM blocchi_posti WHERE id = :id")
                .param("id", bloccoId).query(String.class).single();
        Boolean attivo = jdbcClient.sql("SELECT attivo FROM blocchi_posti_dettagli WHERE blocco_id = :id")
                .param("id", bloccoId).query(Boolean.class).single();
        assertThat(stato).isEqualTo("SCADUTO");
        assertThat(attivo).isFalse();
    }

    @Test
    void concorrenza_stessiPostiChiaviDiverse_un201eUn409() throws Exception {
        UUID a4 = postoId(SALA_1_ID, "A", 4);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            List<Future<Integer>> futures = new ArrayList<>();
            for (UUID user : List.of(USER_1_ID, USER_2_ID)) {
                String key = UUID.randomUUID().toString();
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await(5, TimeUnit.SECONDS);
                    return post("/spettacoli/" + SPETTACOLO_1_ID + "/blocchi-posti", key, bodyBlocco(user, a4)).statusCode();
                }));
            }
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            List<Integer> codes = List.of(
                    futures.get(0).get(10, TimeUnit.SECONDS),
                    futures.get(1).get(10, TimeUnit.SECONDS)
            );
            assertThat(codes).containsExactlyInAnyOrder(201, 409);
        }
    }

    @Test
    void concorrenza_stessaChiaveStessoBody_entrambi201StessoBloccoId() throws Exception {
        UUID a5 = postoId(SALA_1_ID, "A", 5);
        String key = UUID.randomUUID().toString();
        String body = bodyBlocco(USER_1_ID, a5);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<HttpResponse<String>> f1 = pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return post("/spettacoli/" + SPETTACOLO_1_ID + "/blocchi-posti", key, body);
            });
            Future<HttpResponse<String>> f2 = pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return post("/spettacoli/" + SPETTACOLO_1_ID + "/blocchi-posti", key, body);
            });
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            HttpResponse<String> r1 = f1.get(10, TimeUnit.SECONDS);
            HttpResponse<String> r2 = f2.get(10, TimeUnit.SECONDS);
            assertThat(r1.statusCode()).isEqualTo(201);
            assertThat(r2.statusCode()).isEqualTo(201);
            assertThat(readJson(r1).get("bloccoId").asText())
                    .isEqualTo(readJson(r2).get("bloccoId").asText());
        }
    }
}
