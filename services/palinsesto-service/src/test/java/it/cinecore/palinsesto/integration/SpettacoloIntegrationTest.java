package it.cinecore.palinsesto.integration;

import it.cinecore.palinsesto.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SpettacoloIntegrationTest extends AbstractIntegrationTest {

    @Test
    void getSpettacolo_200_404_400() {
        seedSalaEPosti(SALA_1_ID, "Sala 1", 12, 10);
        Instant inizio = Instant.parse("2027-03-10T20:00:00Z");
        Instant fine = Instant.parse("2027-03-10T22:30:00Z");
        seedSpettacolo(SPETTACOLO_1_ID, SALA_1_ID, "Dune: Parte Due", inizio, fine, "PROGRAMMATO", 950);

        HttpResponse<String> ok = get("/spettacoli/" + SPETTACOLO_1_ID);
        assertThat(ok.statusCode()).isEqualTo(200);
        JsonNode json = readJson(ok);
        assertThat(json.get("spettacoloId").asText()).isEqualTo(SPETTACOLO_1_ID.toString());
        assertThat(json.get("titolo").asText()).isEqualTo("Dune: Parte Due");
        assertThat(json.get("salaId").asText()).isEqualTo(SALA_1_ID.toString());
        assertThat(json.get("stato").asText()).isEqualTo("PROGRAMMATO");
        assertThat(json.get("prezzoBaseCentesimi").asInt()).isEqualTo(950);

        HttpResponse<String> notFound = get("/spettacoli/" + UUID.randomUUID());
        assertThat(notFound.statusCode()).isEqualTo(404);
        assertThat(notFound.headers().firstValue("Content-Type").orElse("")).contains("problem+json");

        HttpResponse<String> badRequest = get("/spettacoli/non-uuid");
        assertThat(badRequest.statusCode()).isEqualTo(400);
        assertThat(badRequest.headers().firstValue("Content-Type").orElse("")).contains("problem+json");
    }
}
