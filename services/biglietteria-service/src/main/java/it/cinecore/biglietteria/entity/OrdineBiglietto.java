package it.cinecore.biglietteria.entity;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "ordini_biglietti")
public class OrdineBiglietto {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "spettacolo_id", nullable = false)
    private UUID spettacoloId;

    @Column(name = "blocco_id")
    private UUID bloccoId;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 128)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "stato", nullable = false, length = 25)
    private StatoOrdine stato;

    @Column(name = "totale_centesimi", nullable = false)
    private int totaleCentesimi;

    @Column(name = "creato_il", nullable = false)
    private OffsetDateTime creatoIl;

    @Column(name = "aggiornato_il", nullable = false)
    private OffsetDateTime aggiornatoIl;

    @Column(name = "scade_il")
    private OffsetDateTime scadeIl;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @OneToMany(mappedBy = "ordine", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Biglietto> biglietti = new ArrayList<>();

    protected OrdineBiglietto() {}

    public static OrdineBiglietto nuovoOrdine(
            UUID userId,
            UUID spettacoloId,
            String idempotencyKey,
            int totaleCentesimi,
            OffsetDateTime adesso
    ) {
        if (totaleCentesimi < 0) {
            throw new IllegalArgumentException("Il totale non può essere negativo");
        }
        OrdineBiglietto o = new OrdineBiglietto();
        o.id = UUID.randomUUID();
        o.userId = userId;
        o.spettacoloId = spettacoloId;
        o.idempotencyKey = idempotencyKey;
        o.stato = StatoOrdine.IN_ATTESA_PAGAMENTO;
        o.totaleCentesimi = totaleCentesimi;
        o.creatoIl = adesso;
        o.aggiornatoIl = adesso;
        return o;
    }

    public void aggiungiBiglietto(UUID postoId, String codicePosto, int prezzoCentesimi) {
        this.biglietti.add(new Biglietto(this, this.spettacoloId, postoId, codicePosto, prezzoCentesimi));
    }

    public void registraBlocco(UUID bloccoId, OffsetDateTime scadeIl, OffsetDateTime adesso) {
        if (this.stato != StatoOrdine.IN_ATTESA_PAGAMENTO) {
            throw new IllegalStateException("Impossibile registrare blocco nello stato " + this.stato);
        }
        if (scadeIl == null || !scadeIl.isAfter(this.creatoIl)) {
            throw new IllegalArgumentException("scadeIl deve essere successivo a creatoIl");
        }
        this.bloccoId = bloccoId;
        this.scadeIl = scadeIl;
        this.aggiornatoIl = adesso;
    }

    public void segnaPagato(OffsetDateTime adesso) {
        if (this.stato == StatoOrdine.PAGATO || this.stato == StatoOrdine.CONFERMATO) {
            return;
        }
        if (this.stato != StatoOrdine.IN_ATTESA_PAGAMENTO) {
            throw new IllegalStateException("Transizione non valida da " + this.stato + " a PAGATO");
        }
        this.stato = StatoOrdine.PAGATO;
        this.aggiornatoIl = adesso;
    }

    public void conferma(OffsetDateTime adesso) {
        if (this.stato == StatoOrdine.CONFERMATO) {
            return;
        }
        if (this.stato != StatoOrdine.PAGATO) {
            throw new IllegalStateException("Transizione non valida da " + this.stato + " a CONFERMATO");
        }
        this.stato = StatoOrdine.CONFERMATO;
        this.aggiornatoIl = adesso;
    }

    public void annulla(OffsetDateTime adesso) {
        if (this.stato == StatoOrdine.ANNULLATO || this.stato == StatoOrdine.SCADUTO) {
            return;
        }
        if (this.stato == StatoOrdine.CONFERMATO) {
            throw new IllegalStateException("Un ordine confermato non può essere annullato");
        }
        this.stato = StatoOrdine.ANNULLATO;
        this.aggiornatoIl = adesso;
    }

    public void scadi(OffsetDateTime adesso) {
        if (this.stato == StatoOrdine.SCADUTO || this.stato == StatoOrdine.ANNULLATO) {
            return;
        }
        if (this.stato != StatoOrdine.IN_ATTESA_PAGAMENTO) {
            throw new IllegalStateException("Solo un ordine in attesa può scadere");
        }
        this.stato = StatoOrdine.SCADUTO;
        this.aggiornatoIl = adesso;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getSpettacoloId() { return spettacoloId; }
    public UUID getBloccoId() { return bloccoId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public StatoOrdine getStato() { return stato; }
    public int getTotaleCentesimi() { return totaleCentesimi; }
    public OffsetDateTime getCreatoIl() { return creatoIl; }
    public OffsetDateTime getAggiornatoIl() { return aggiornatoIl; }
    public OffsetDateTime getScadeIl() { return scadeIl; }
    public Long getVersion() { return version; }
    public List<Biglietto> getBiglietti() { return Collections.unmodifiableList(biglietti); }
}