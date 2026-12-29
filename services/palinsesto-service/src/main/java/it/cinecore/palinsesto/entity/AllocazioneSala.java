package it.cinecore.palinsesto.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "allocazioni_sala")
public class AllocazioneSala {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "evento_id", nullable = false)
    private UUID eventoId;

    @Column(name = "sala_id", nullable = false)
    private UUID salaId;

    @Column(name = "idempotency_key", nullable = false)
    private UUID idempotencyKey;

    @Column(name = "inizio", nullable = false)
    private Instant inizio;

    @Column(name = "fine", nullable = false)
    private Instant fine;

    @Column(name = "numero_partecipanti", nullable = false)
    private int numeroPartecipanti;

    @Enumerated(EnumType.STRING)
    @Column(name = "stato", nullable = false, length = 20)
    private StatoAllocazione stato;

    @Column(name = "creata_il", nullable = false)
    private Instant creataIl;

    @Column(name = "scade_il", nullable = false)
    private Instant scadeIl;

    protected AllocazioneSala() {
    }

    public AllocazioneSala(
            UUID eventoId,
            UUID salaId,
            UUID idempotencyKey,
            Instant inizio,
            Instant fine,
            int numeroPartecipanti,
            Instant creataIl,
            Instant scadeIl
    ) {
        this.eventoId = eventoId;
        this.salaId = salaId;
        this.idempotencyKey = idempotencyKey;
        this.inizio = inizio;
        this.fine = fine;
        this.numeroPartecipanti = numeroPartecipanti;
        this.stato = StatoAllocazione.OPZIONATA;
        this.creataIl = creataIl;
        this.scadeIl = scadeIl;
    }

    public void conferma() { this.stato = StatoAllocazione.CONFERMATA; }
    public void rilascia() { this.stato = StatoAllocazione.RILASCIATA; }
    public void segnaScaduta() { this.stato = StatoAllocazione.SCADUTA; }

    public UUID getId() { return id; }
    public UUID getEventoId() { return eventoId; }
    public UUID getSalaId() { return salaId; }
    public UUID getIdempotencyKey() { return idempotencyKey; }
    public Instant getInizio() { return inizio; }
    public Instant getFine() { return fine; }
    public int getNumeroPartecipanti() { return numeroPartecipanti; }
    public StatoAllocazione getStato() { return stato; }
    public Instant getCreataIl() { return creataIl; }
    public Instant getScadeIl() { return scadeIl; }
}