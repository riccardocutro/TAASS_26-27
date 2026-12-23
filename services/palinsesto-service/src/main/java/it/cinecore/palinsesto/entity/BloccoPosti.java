package it.cinecore.palinsesto.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "blocchi_posti")
public class BloccoPosti {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "spettacolo_id", nullable = false)
    private UUID spettacoloId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "stato", nullable = false, length = 20)
    private StatoBlocco stato;

    @Column(name = "creato_il", nullable = false)
    private Instant creatoIl;

    @Column(name = "scade_il", nullable = false)
    private Instant scadeIl;

    protected BloccoPosti() {
    }

    public BloccoPosti(
            UUID spettacoloId,
            UUID userId,
            String idempotencyKey,
            Instant creatoIl,
            Instant scadeIl
    ) {
        this.spettacoloId = spettacoloId;
        this.userId = userId;
        this.idempotencyKey = idempotencyKey;
        this.stato = StatoBlocco.ATTIVO;
        this.creatoIl = creatoIl;
        this.scadeIl = scadeIl;
    }

    public void conferma() { this.stato = StatoBlocco.CONFERMATO; }
    public void rilascia() { this.stato = StatoBlocco.RILASCIATO; }
    public void segnaScaduto() { this.stato = StatoBlocco.SCADUTO; }

    public UUID getId() { return id; }
    public UUID getSpettacoloId() { return spettacoloId; }
    public UUID getUserId() { return userId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public StatoBlocco getStato() { return stato; }
    public Instant getCreatoIl() { return creatoIl; }
    public Instant getScadeIl() { return scadeIl; }
}
