package it.cinecore.biglietteria.entity;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "biglietti")
public class Biglietto {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ordine_id", nullable = false)
    private OrdineBiglietto ordine;

    @Column(name = "spettacolo_id", nullable = false)
    private UUID spettacoloId;

    @Column(name = "posto_id", nullable = false)
    private UUID postoId;

    @Column(name = "codice_posto", nullable = false, length = 16)
    private String codicePosto;

    @Column(name = "prezzo_centesimi", nullable = false)
    private int prezzoCentesimi;

    protected Biglietto() {}

    Biglietto(OrdineBiglietto ordine, UUID spettacoloId, UUID postoId, String codicePosto, int prezzoCentesimi) {
        if (prezzoCentesimi < 0) {
            throw new IllegalArgumentException("Il prezzo non può essere negativo");
        }
        this.id = UUID.randomUUID();
        this.ordine = ordine;
        this.spettacoloId = spettacoloId;
        this.postoId = postoId;
        this.codicePosto = codicePosto;
        this.prezzoCentesimi = prezzoCentesimi;
    }

    public UUID getId() { return id; }
    public UUID getSpettacoloId() { return spettacoloId; }
    public UUID getPostoId() { return postoId; }
    public String getCodicePosto() { return codicePosto; }
    public int getPrezzoCentesimi() { return prezzoCentesimi; }
}