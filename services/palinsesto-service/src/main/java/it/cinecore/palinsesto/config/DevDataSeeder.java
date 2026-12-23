package it.cinecore.palinsesto.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.UUID;

@Component
@Profile("dev")
public class DevDataSeeder implements ApplicationRunner {
    private static final UUID SALA_1_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID SALA_2_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID SPETTACOLO_1_ID = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID SPETTACOLO_2_ID = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");

    private final JdbcClient jdbcClient;

    public DevDataSeeder(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        insertSala(SALA_1_ID, "Sala 1", 120);
        insertSala(SALA_2_ID, "Sala 2", 80);

        insertSpettacolo(
                SPETTACOLO_1_ID,
                SALA_1_ID,
                "Dune: Parte Due",
                OffsetDateTime.parse("2026-12-23T20:00:00Z"),
                OffsetDateTime.parse("2026-12-23T22:45:00Z"),
                "PROGRAMMATO",
                950
        );
        insertSpettacolo(
                SPETTACOLO_2_ID,
                SALA_2_ID,
                "Oppenheimer",
                OffsetDateTime.parse("2026-12-24T17:30:00Z"),
                OffsetDateTime.parse("2026-12-24T20:30:00Z"),
                "PROGRAMMATO",
                850
        );
        insertPostiSala(SALA_1_ID, 12, 10);
        insertPostiSala(SALA_2_ID, 8, 10);
    }

    private void insertSala(UUID id, String nome, int capienza) {
        jdbcClient.sql("""
                INSERT INTO sale (id, nome, capienza)
                VALUES (:id, :nome, :capienza)
                ON CONFLICT DO NOTHING
                """)
                .param("id", id)
                .param("nome", nome)
                .param("capienza", capienza)
                .update();
    }

    private void insertSpettacolo(
            UUID id,
            UUID salaId,
            String titolo,
            OffsetDateTime inizio,
            OffsetDateTime fine,
            String stato,
            int prezzoBaseCentesimi
    ) {
        jdbcClient.sql("""
                INSERT INTO spettacoli (id, sala_id, titolo, inizio, fine, stato, prezzo_base_centesimi)
                VALUES (:id, :salaId, :titolo, :inizio, :fine, :stato, :prezzo)
                ON CONFLICT (id) DO NOTHING
                """)
                .param("id", id)
                .param("salaId", salaId)
                .param("titolo", titolo)
                .param("inizio", inizio)
                .param("fine", fine)
                .param("stato", stato)
                .param("prezzo", prezzoBaseCentesimi)
                .update();
    }

    private void insertPostiSala(UUID salaId, int numFile, int postiPerFila) {
        for (int f = 0; f < numFile; f++) {
            String fila = String.valueOf((char) ('A' + f));
            for (int numero = 1; numero <= postiPerFila; numero++) {
                String key = salaId + ":" + fila + ":" + numero;
                UUID postoId = UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
                jdbcClient.sql("""
                    INSERT INTO posti (id, sala_id, fila, numero)
                    VALUES (:id, :salaId, :fila, :numero)
                    ON CONFLICT DO NOTHING
                    """)
                        .param("id", postoId)
                        .param("salaId", salaId)
                        .param("fila", fila)
                        .param("numero", numero)
                        .update();
            }
        }
    }

}
