package it.cinecore.palinsesto.repository;

import it.cinecore.palinsesto.dto.PostoDto;
import it.cinecore.palinsesto.entity.StatoPosto;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.List;

@Repository
public class PostoQueryRepository {

    private final JdbcClient jdbcClient;

    public PostoQueryRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public List<PostoDto> findStatoPostiBySpettacolo(UUID spettacoloId, Instant now) {
        return jdbcClient.sql("""
                SELECT
                    p.id AS posto_id,
                    p.fila,
                    p.numero,
                    CASE
                        WHEN b.stato = 'CONFERMATO' THEN 'VENDUTO'
                        WHEN b.stato = 'ATTIVO' AND b.scade_il > :now THEN 'BLOCCATO'
                        ELSE 'LIBERO'
                    END AS stato
                FROM spettacoli s
                JOIN posti p ON p.sala_id = s.sala_id
                LEFT JOIN blocchi_posti_dettagli d
                       ON d.spettacolo_id = s.id
                      AND d.posto_id = p.id
                      AND d.attivo = TRUE
                LEFT JOIN blocchi_posti b
                       ON b.id = d.blocco_id
                WHERE s.id = :spettacoloId
                ORDER BY LENGTH(p.fila), p.fila, p.numero
                """)
                .param("spettacoloId", spettacoloId)
                .param("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
                .query((rs, rowNum) -> new PostoDto(
                        rs.getObject("posto_id", UUID.class),
                        rs.getString("fila") + rs.getInt("numero"),
                        StatoPosto.valueOf(rs.getString("stato"))
                ))
                .list();
    }

    public int scadiBlocchi(UUID spettacoloId, Instant now) {
        return jdbcClient.sql("""
                WITH scaduti AS (
                    UPDATE blocchi_posti
                    SET stato = 'SCADUTO'
                    WHERE spettacolo_id = :spettacoloId
                      AND stato = 'ATTIVO'
                      AND scade_il <= :now
                    RETURNING id
                )
                UPDATE blocchi_posti_dettagli
                SET attivo = FALSE
                WHERE blocco_id IN (SELECT id FROM scaduti)
                """)
                .param("spettacoloId", spettacoloId)
                .param("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
                .update();
    }
}