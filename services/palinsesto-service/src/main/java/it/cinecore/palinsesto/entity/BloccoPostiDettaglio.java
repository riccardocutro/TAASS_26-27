package it.cinecore.palinsesto.entity;

import jakarta.persistence.*;

import java.util.UUID;

@Entity
@Table(name = "blocchi_posti_dettagli")
@IdClass(BloccoPostiDettaglioId.class)
public class BloccoPostiDettaglio {

    @Id
    @Column(name = "blocco_id", nullable = false)
    private UUID bloccoId;

    @Id
    @Column(name = "posto_id", nullable = false)
    private UUID postoId;

    @Column(name = "spettacolo_id", nullable = false)
    private UUID spettacoloId;

    @Column(name = "attivo", nullable = false)
    private boolean attivo;

    protected BloccoPostiDettaglio() {
    }

    public BloccoPostiDettaglio(UUID bloccoId, UUID spettacoloId, UUID postoId) {
        this.bloccoId = bloccoId;
        this.spettacoloId = spettacoloId;
        this.postoId = postoId;
        this.attivo = true;
    }

    public UUID getBloccoId() { return bloccoId; }
    public UUID getPostoId() { return postoId; }
    public UUID getSpettacoloId() { return spettacoloId; }
    public boolean isAttivo() { return attivo; }
}