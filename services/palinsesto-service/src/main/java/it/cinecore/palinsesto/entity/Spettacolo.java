package it.cinecore.palinsesto.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "spettacoli")
public class Spettacolo {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "sala_id", nullable = false)
    private UUID salaId;

    @Column(name = "titolo", nullable = false, length = 200)
    private String titolo;

    @Column(name = "inizio", nullable = false)
    private Instant inizio;

    @Column(name = "fine", nullable = false)
    private Instant fine;

    @Enumerated(EnumType.STRING)
    @Column(name = "stato", nullable = false, length = 20)
    private StatoSpettacolo stato;

    @Column(name = "prezzo_base_centesimi", nullable = false)
    private int prezzoBaseCentesimi;

    protected Spettacolo() {
    }

    public Spettacolo(
            UUID salaId,
            String titolo,
            Instant inizio,
            Instant fine,
            StatoSpettacolo stato,
            int prezzoBaseCentesimi
    ) {
        this.salaId = salaId;
        this.titolo = titolo;
        this.inizio = inizio;
        this.fine = fine;
        this.stato = stato;
        this.prezzoBaseCentesimi = prezzoBaseCentesimi;
    }

    public UUID getId() {
        return id;
    }

    public UUID getSalaId() {
        return salaId;
    }

    public String getTitolo() {
        return titolo;
    }

    public Instant getInizio() {
        return inizio;
    }

    public Instant getFine() {
        return fine;
    }

    public StatoSpettacolo getStato() {
        return stato;
    }

    public int getPrezzoBaseCentesimi() {
        return prezzoBaseCentesimi;
    }

    public void cancella() {
        this.stato = StatoSpettacolo.CANCELLATO;
    }
}
