package it.cinecore.palinsesto.support;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;


import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public abstract class AbstractIntegrationTest {

    protected static final String BASE_PATH = "/internal/palinsesto";
    protected static final UUID SALA_1_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    protected static final UUID SALA_2_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    protected static final UUID SPETTACOLO_1_ID = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    protected static final UUID USER_1_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    protected static final UUID USER_2_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");

    protected static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    protected static final JsonMapper JSON = JsonMapper.builder().build();
    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void configureDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @LocalServerPort
    protected int port;

    @Autowired
    protected JdbcClient jdbcClient;

    @BeforeEach
    void resetDatabase() {
        jdbcClient.sql("""
                TRUNCATE TABLE
                    blocchi_posti_dettagli,
                    blocchi_posti,
                    allocazioni_sala,
                    posti,
                    spettacoli,
                    sale
                CASCADE
                """).update();
    }

    protected String baseUrl() {
        return "http://localhost:" + port + BASE_PATH;
    }

    protected HttpResponse<String> send(String method, String path, String body, Map<String, String> headers) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl() + path))
                    .timeout(Duration.ofSeconds(10));
            if (headers != null) {
                headers.forEach(builder::header);
            }
            if (body != null) {
                builder.header("Content-Type", "application/json");
                builder.method(method, HttpRequest.BodyPublishers.ofString(body));
            } else {
                builder.method(method, HttpRequest.BodyPublishers.noBody());
            }
            return HTTP.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        } catch (Exception ex) {
            throw new RuntimeException("Errore chiamata HTTP " + method + " " + path, ex);
        }
    }

    protected HttpResponse<String> get(String path) {
        return send("GET", path, null, Map.of());
    }

    protected HttpResponse<String> post(String path, String idempotencyKey, String jsonBody) {
        Map<String, String> headers = idempotencyKey == null
                ? Map.of()
                : Map.of("Idempotency-Key", idempotencyKey);
        return send("POST", path, jsonBody, headers);
    }

    protected HttpResponse<String> put(String path) {
        return send("PUT", path, null, Map.of());
    }

    protected HttpResponse<String> delete(String path) {
        return send("DELETE", path, null, Map.of());
    }

    protected JsonNode readJson(HttpResponse<String> response) {
        return JSON.readTree(response.body());
    }

    protected Instant nowMicros() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    protected OffsetDateTime toUtc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    protected UUID postoId(UUID salaId, String fila, int numero) {
        String key = salaId + ":" + fila + ":" + numero;
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
    }

    protected void seedSalaEPosti(UUID salaId, String nome, int numFile, int postiPerFila) {
        int capienza = numFile * postiPerFila;
        jdbcClient.sql("INSERT INTO sale (id, nome, capienza) VALUES (:id, :nome, :capienza)")
                .param("id", salaId)
                .param("nome", nome)
                .param("capienza", capienza)
                .update();

        for (int f = 0; f < numFile; f++) {
            String fila = String.valueOf((char) ('A' + f));
            for (int n = 1; n <= postiPerFila; n++) {
                jdbcClient.sql("INSERT INTO posti (id, sala_id, fila, numero) VALUES (:id, :salaId, :fila, :numero)")
                        .param("id", postoId(salaId, fila, n))
                        .param("salaId", salaId)
                        .param("fila", fila)
                        .param("numero", n)
                        .update();
            }
        }
    }

    protected void seedSpettacolo(
            UUID id, UUID salaId, String titolo, Instant inizio, Instant fine, String stato, int prezzoCentesimi
    ) {
        jdbcClient.sql("""
                INSERT INTO spettacoli (id, sala_id, titolo, inizio, fine, stato, prezzo_base_centesimi)
                VALUES (:id, :salaId, :titolo, :inizio, :fine, :stato, :prezzo)
                """)
                .param("id", id)
                .param("salaId", salaId)
                .param("titolo", titolo)
                .param("inizio", toUtc(inizio))
                .param("fine", toUtc(fine))
                .param("stato", stato)
                .param("prezzo", prezzoCentesimi)
                .update();
    }

    /** Retrodata un blocco preservando chk_blocchi_scadenza (scade_il > creato_il), senza Thread.sleep. */
    protected void scadiBloccoViaSql(UUID bloccoId) {
        Instant now = nowMicros();
        jdbcClient.sql("""
                UPDATE blocchi_posti
                SET creato_il = :creato, scade_il = :scade
                WHERE id = :id
                """)
                .param("creato", toUtc(now.minusSeconds(600)))
                .param("scade", toUtc(now.minusSeconds(60)))
                .param("id", bloccoId)
                .update();
    }

    /** Retrodata un'allocazione preservando chk_allocazioni_scadenza (scade_il > creata_il). */
    protected void scadiAllocazioneViaSql(UUID allocazioneId) {
        Instant now = nowMicros();
        jdbcClient.sql("""
                UPDATE allocazioni_sala
                SET creata_il = :creata, scade_il = :scade
                WHERE id = :id
                """)
                .param("creata", toUtc(now.minusSeconds(7200)))
                .param("scade", toUtc(now.minusSeconds(60)))
                .param("id", allocazioneId)
                .update();
    }
}

