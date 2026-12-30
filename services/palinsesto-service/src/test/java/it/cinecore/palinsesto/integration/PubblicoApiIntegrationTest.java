package it.cinecore.palinsesto.integration;

import it.cinecore.palinsesto.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PubblicoApiIntegrationTest extends AbstractIntegrationTest {

    private static final Map<String, String> STAFF = Map.of(
            "X-User-Id", "99999999-9999-9999-9999-999999999999",
            "X-User-Role", "STAFF"
    );

    private HttpResponse<String> api(String method, String path, String body, Map<String, String> headers) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder()
                    .uri(URI.create("http://localhost:" + port + "/api/palinsesto" + path))
                    .timeout(Duration.ofSeconds(10));
            headers.forEach(b::header);
            if (body != null) {
                b.header("Content-Type", "application/json")
                        .method(method, HttpRequest.BodyPublishers.ofString(body));
            } else {
                b.method(method, HttpRequest.BodyPublishers.noBody());
            }
            return HTTP.send(b.build(), HttpResponse.BodyHandlers.ofString());
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }

    @Test
    void authStub_401e403_suScritture() {
        String body = "{\"nome\":\"Sala 3\",\"numeroFile\":3,\"postiPerFila\":5}";
        assertThat(api("POST", "/sale", body, Map.of()).statusCode()).isEqualTo(401);
        assertThat(api("POST", "/sale", body, Map.of("X-User-Id", "bad", "X-User-Role", "STAFF")).statusCode()).isEqualTo(401);
        assertThat(api("POST", "/sale", body, Map.of("X-User-Id", USER_1_ID.toString(), "X-User-Role", "SPETTATORE")).statusCode()).isEqualTo(403);
        assertThat(api("GET", "/sale", null, Map.of()).statusCode()).isEqualTo(200);
    }

    @Test
    void creaSala_eSpettacolo_conControlloSovrapposizione() {
        HttpResponse<String> salaRes = api("POST", "/sale", "{\"nome\":\"Sala 3\",\"numeroFile\":3,\"postiPerFila\":5}", STAFF);
        assertThat(salaRes.statusCode()).isEqualTo(201);
        UUID salaId = UUID.fromString(readJson(salaRes).get("salaId").asText());
        assertThat(readJson(salaRes).get("capienza").asInt()).isEqualTo(15);
        assertThat(api("POST", "/sale", "{\"nome\":\"Sala 3\",\"numeroFile\":2,\"postiPerFila\":5}", STAFF).statusCode()).isEqualTo(409);

        Instant inizio = Instant.now().plus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        Instant fine = inizio.plus(2, ChronoUnit.HOURS);
        String s1 = "{\"salaId\":\"" + salaId + "\",\"titolo\":\"Film 1\",\"inizio\":\"" + inizio + "\",\"fine\":\"" + fine + "\",\"prezzoBaseCentesimi\":900}";
        String sOverlap = "{\"salaId\":\"" + salaId + "\",\"titolo\":\"Film 2\",\"inizio\":\"" + inizio.plus(30, ChronoUnit.MINUTES) + "\",\"fine\":\"" + fine.plus(30, ChronoUnit.MINUTES) + "\",\"prezzoBaseCentesimi\":900}";

        HttpResponse<String> created = api("POST", "/spettacoli", s1, STAFF);
        assertThat(created.statusCode()).isEqualTo(201);
        assertThat(api("POST", "/spettacoli", sOverlap, STAFF).statusCode()).isEqualTo(409);
        assertThat(readJson(api("GET", "/spettacoli", null, Map.of())).size()).isEqualTo(1);
    }

    @Test
    void cancellaSpettacolo_rilasciaSoloBlocchiAttivi() {
        seedSalaEPosti(SALA_1_ID, "Sala 1", 2, 5);
        Instant inizio = Instant.now().plus(3, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        seedSpettacolo(SPETTACOLO_1_ID, SALA_1_ID, "Dune", inizio, inizio.plus(2, ChronoUnit.HOURS), "PROGRAMMATO", 950);

        UUID a1 = postoId(SALA_1_ID, "A", 1);
        UUID a2 = postoId(SALA_1_ID, "A", 2);
        UUID bloccoAttivo = UUID.fromString(readJson(
                post("/spettacoli/" + SPETTACOLO_1_ID + "/blocchi-posti", UUID.randomUUID().toString(),
                        "{\"userId\":\"" + USER_1_ID + "\",\"postiIds\":[\"" + a1 + "\"]}")
        ).get("bloccoId").asText());
        UUID bloccoVenduto = UUID.fromString(readJson(
                post("/spettacoli/" + SPETTACOLO_1_ID + "/blocchi-posti", UUID.randomUUID().toString(),
                        "{\"userId\":\"" + USER_2_ID + "\",\"postiIds\":[\"" + a2 + "\"]}")
        ).get("bloccoId").asText());
        put("/blocchi-posti/" + bloccoVenduto + "/conferma");

        JsonNode cancellato = readJson(api("PUT", "/spettacoli/" + SPETTACOLO_1_ID + "/cancella", null, STAFF));
        assertThat(cancellato.get("stato").asText()).isEqualTo("CANCELLATO");
        assertThat(api("PUT", "/spettacoli/" + SPETTACOLO_1_ID + "/cancella", null, STAFF).statusCode()).isEqualTo(200);

        assertThat(jdbcClient.sql("SELECT stato FROM blocchi_posti WHERE id = :id").param("id", bloccoAttivo).query(String.class).single()).isEqualTo("RILASCIATO");
        assertThat(jdbcClient.sql("SELECT stato FROM blocchi_posti WHERE id = :id").param("id", bloccoVenduto).query(String.class).single()).isEqualTo("CONFERMATO");
        assertThat(readJson(api("GET", "/spettacoli", null, Map.of())).size()).isZero();
    }
}
