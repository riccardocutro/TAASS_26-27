package it.cinecore.palinsesto.repository;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.Map;
import java.time.ZoneOffset;

@Repository
public class AllocazioneQueryRepository {

    public record SalaRow(UUID id, String nome, int capienza) {}

    public record Intervallo(Instant inizio, Instant fine) {
        public boolean sovrappone(Intervallo other) {
            return this.inizio.isBefore(other.fine) && this.fine.isAfter(other.inizio);
        }
    }

    public record SpettacoloRow(UUID id, UUID salaId, Instant inizio, Instant fine) {
        public Intervallo intervallo() { return new Intervallo(inizio, fine); }
    }

    public record AllocazioneAttivaRow(UUID salaId, Instant inizio, Instant fine) {
        public Intervallo intervallo() { return new Intervallo(inizio, fine); }
    }

    private final JdbcClient jdbcClient;

    public AllocazioneQueryRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public List<SalaRow> findAllSaleOrderByCapienza() {
        return jdbcClient.sql("""
                SELECT id, nome, capienza
                FROM sale
                ORDER BY capienza ASC, id ASC
                """)
                .query((rs, rowNum) -> new SalaRow(
                        rs.getObject("id", UUID.class),
                        rs.getString("nome"),
                        rs.getInt("capienza")
                ))
                .list();
    }

    public Optional<SalaRow> lockSalaById(UUID salaId) {
        return jdbcClient.sql("""
                SELECT id, nome, capienza
                FROM sale
                WHERE id = :salaId
                FOR UPDATE
                """)
                .param("salaId", salaId)
                .query((rs, rowNum) -> new SalaRow(
                        rs.getObject("id", UUID.class),
                        rs.getString("nome"),
                        rs.getInt("capienza")
                ))
                .optional();
    }

    public void lockAllSaleOrdered() {
        jdbcClient.sql("SELECT id FROM sale ORDER BY id ASC FOR UPDATE")
                .query((rs, rowNum) -> rs.getObject("id", UUID.class))
                .list();
    }

    public void lockSpettacoloForShare(UUID spettacoloId) {
        jdbcClient.sql("SELECT id FROM spettacoli WHERE id = :id FOR SHARE")
                .param("id", spettacoloId)
                .query((rs, rowNum) -> rs.getObject("id", UUID.class))
                .optional();
    }

    public int scadiAllocazioniSala(UUID salaId, Instant now) {
        return jdbcClient.sql("""
                UPDATE allocazioni_sala
                SET stato = 'SCADUTA'
                WHERE sala_id = :salaId
                  AND stato = 'OPZIONATA'
                  AND scade_il <= :now
                """)
                .param("salaId", salaId)
                .param("now", toUtc(now))
                .update();
    }

    public boolean existsAllocazioneAttivaOnSala(UUID salaId, Instant inizio, Instant fine, Instant now) {
        Boolean exists = jdbcClient.sql("""
                SELECT EXISTS (
                    SELECT 1
                    FROM allocazioni_sala
                    WHERE sala_id = :salaId
                      AND (stato = 'CONFERMATA' OR (stato = 'OPZIONATA' AND scade_il > :now))
                      AND tstzrange(inizio, fine, '[)') && tstzrange(:inizio, :fine, '[)')
                )
                """)
                .param("salaId", salaId)
                .param("inizio", toUtc(inizio))
                .param("fine", toUtc(fine))
                .param("now", toUtc(now))
                .query(Boolean.class)
                .single();
        return Boolean.TRUE.equals(exists);
    }

    public List<AllocazioneAttivaRow> findAllocazioniAttiveInIntervallo(
            Instant inizio, Instant fine, Instant now
    ) {
        return jdbcClient.sql("""
                SELECT sala_id, inizio, fine
                FROM allocazioni_sala
                WHERE (stato = 'CONFERMATA' OR (stato = 'OPZIONATA' AND scade_il > :now))
                  AND tstzrange(inizio, fine, '[)') && tstzrange(:inizio, :fine, '[)')
                """)
                .param("inizio", toUtc(inizio))
                .param("fine", toUtc(fine))
                .param("now", toUtc(now))
                .query((rs, rowNum) -> new AllocazioneAttivaRow(
                        rs.getObject("sala_id", UUID.class),
                        rs.getObject("inizio", OffsetDateTime.class).toInstant(),
                        rs.getObject("fine", OffsetDateTime.class).toInstant()
                ))
                .list();
    }

    public List<SpettacoloRow> findSpettacoliProgrammatiInIntervallo(Instant inizio, Instant fine) {
        return jdbcClient.sql("""
                SELECT id, sala_id, inizio, fine
                FROM spettacoli
                WHERE stato = 'PROGRAMMATO'
                  AND tstzrange(inizio, fine, '[)') && tstzrange(:inizio, :fine, '[)')
                ORDER BY id ASC
                """)
                .param("inizio", toUtc(inizio))
                .param("fine", toUtc(fine))
                .query((rs, rowNum) -> new SpettacoloRow(
                        rs.getObject("id", UUID.class),
                        rs.getObject("sala_id", UUID.class),
                        rs.getObject("inizio", OffsetDateTime.class).toInstant(),
                        rs.getObject("fine", OffsetDateTime.class).toInstant()
                ))
                .list();
    }

    public List<SpettacoloRow> lockSpettacoliProgrammatiInIntervallo(Instant inizio, Instant fine) {
        return jdbcClient.sql("""
                SELECT id, sala_id, inizio, fine
                FROM spettacoli
                WHERE stato = 'PROGRAMMATO'
                  AND tstzrange(inizio, fine, '[)') && tstzrange(:inizio, :fine, '[)')
                ORDER BY id ASC
                FOR UPDATE
                """)
                .param("inizio", toUtc(inizio))
                .param("fine", toUtc(fine))
                .query((rs, rowNum) -> new SpettacoloRow(
                        rs.getObject("id", UUID.class),
                        rs.getObject("sala_id", UUID.class),
                        rs.getObject("inizio", OffsetDateTime.class).toInstant(),
                        rs.getObject("fine", OffsetDateTime.class).toInstant()
                ))
                .list();
    }

    public Map<UUID, Set<String>> findCoordinatePostiPerSala(Collection<UUID> salaIds) {
        if (salaIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, Set<String>> result = new HashMap<>();
        jdbcClient.sql("""
                SELECT sala_id, fila || ':' || numero AS coord
                FROM posti
                WHERE sala_id IN (:salaIds)
                """)
                .param("salaIds", salaIds)
                .query((rs, rowNum) -> {
                    result.computeIfAbsent(rs.getObject("sala_id", UUID.class), k -> new HashSet<>())
                            .add(rs.getString("coord"));
                    return null;
                })
                .list();
        return result;
    }

    public Set<String> findCoordinatePostiOccupati(UUID spettacoloId, Instant now) {
        List<String> coords = jdbcClient.sql("""
                SELECT p.fila || ':' || p.numero AS coord
                FROM blocchi_posti_dettagli d
                JOIN blocchi_posti b ON b.id = d.blocco_id
                JOIN posti p ON p.id = d.posto_id
                WHERE d.spettacolo_id = :spettacoloId
                  AND d.attivo = TRUE
                  AND (b.stato = 'CONFERMATO' OR (b.stato = 'ATTIVO' AND b.scade_il > :now))
                """)
                .param("spettacoloId", spettacoloId)
                .param("now", toUtc(now))
                .query(String.class)
                .list();
        return new HashSet<>(coords);
    }

    public int spostaPostiAttivi(UUID spettacoloId, UUID salaOrigineId, UUID salaDestId) {
        return jdbcClient.sql("""
                UPDATE blocchi_posti_dettagli d
                SET posto_id = p_new.id
                FROM posti p_old
                JOIN posti p_new
                  ON p_new.sala_id = :salaDestId
                 AND p_new.fila = p_old.fila
                 AND p_new.numero = p_old.numero
                WHERE d.spettacolo_id = :spettacoloId
                  AND d.attivo = TRUE
                  AND d.posto_id = p_old.id
                  AND p_old.sala_id = :salaOrigineId
                """)
                .param("spettacoloId", spettacoloId)
                .param("salaOrigineId", salaOrigineId)
                .param("salaDestId", salaDestId)
                .update();
    }

    public int spostaSpettacoloInSala(UUID spettacoloId, UUID salaDestId) {
        return jdbcClient.sql("""
                UPDATE spettacoli
                SET sala_id = :salaDestId
                WHERE id = :spettacoloId
                """)
                .param("spettacoloId", spettacoloId)
                .param("salaDestId", salaDestId)
                .update();
    }

    private OffsetDateTime toUtc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}