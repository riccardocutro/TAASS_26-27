package it.cinecore.eventi.entity;

import it.cinecore.eventi.exception.AnticipoInsufficienteException;
import it.cinecore.eventi.exception.PreventivoScadutoException;
import it.cinecore.eventi.exception.RichiestaNonValidaException;
import it.cinecore.eventi.exception.TransizioneStatoNonValidaException;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Aggregate root del bounded context Eventi: la richiesta di una sala da parte di un
 * organizzatore, dal primo contatto alla conferma (o alla chiusura).
 *
 * Entita "ricca": le regole di business (anticipo minimo, transizioni di stato ammesse,
 * validita del preventivo).
 * lo stato cambia solo attraverso le operazioni di dominio.
 */
@Entity
@Table(name = "prenotazione_evento")
public class PrenotazioneEvento {

    public static final int GIORNI_ANTICIPO_MINIMO = 14;

    @Id
    private UUID id;

    @Version
    private Long version;

    @Embedded
    private ClienteAziendale cliente;

    @Column(nullable = false)
    private OffsetDateTime inizio;

    @Column(nullable = false)
    private OffsetDateTime fine;

    @Column(nullable = false)
    private int numeroPartecipanti;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "prenotazione_evento_servizi",
            joinColumns = @JoinColumn(name = "prenotazione_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "servizio", nullable = false)
    private Set<ServizioAccessorio> serviziAccessori = EnumSet.noneOf(ServizioAccessorio.class);

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatoPrenotazione stato;

    private UUID salaId;
    private UUID allocazioneId;
    private OffsetDateTime scadenzaOpzione;

    @Embedded
    private Preventivo preventivo;

    @Column(nullable = false)
    private OffsetDateTime creataIl;

    protected PrenotazioneEvento() {
    }

    public static PrenotazioneEvento nuovaRichiesta(ClienteAziendale cliente,
                                                    OffsetDateTime inizio,
                                                    OffsetDateTime fine,
                                                    int numeroPartecipanti,
                                                    Set<ServizioAccessorio> serviziAccessori,
                                                    OffsetDateTime adesso) {
        if (cliente == null) {
            throw new RichiestaNonValidaException("Il cliente e obbligatorio");
        }
        if (inizio == null || fine == null || !fine.isAfter(inizio)) {
            throw new RichiestaNonValidaException("La fine dell'evento deve essere successiva all'inizio");
        }
        if (numeroPartecipanti < 1) {
            throw new RichiestaNonValidaException("Serve almeno un partecipante");
        }
        OffsetDateTime primaDataUtile = adesso.plusDays(GIORNI_ANTICIPO_MINIMO);
        if (inizio.isBefore(primaDataUtile)) {
            throw new AnticipoInsufficienteException(inizio, primaDataUtile);
        }

        PrenotazioneEvento p = new PrenotazioneEvento();
        p.id = UUID.randomUUID();
        p.cliente = cliente;
        p.inizio = inizio;
        p.fine = fine;
        p.numeroPartecipanti = numeroPartecipanti;
        if (serviziAccessori != null && !serviziAccessori.isEmpty()) {
            p.serviziAccessori = EnumSet.copyOf(serviziAccessori);
        }
        p.stato = StatoPrenotazione.RICHIESTA;
        p.creataIl = adesso;
        return p;
    }

    /** RICHIESTA -> PREVENTIVO_EMESSO*/
    public void emettiPreventivo(UUID salaId, UUID allocazioneId,
                                 OffsetDateTime scadenzaOpzione, Preventivo preventivo) {
        verificaStato(StatoPrenotazione.RICHIESTA, "emettiPreventivo");
        Objects.requireNonNull(salaId, "salaId");
        Objects.requireNonNull(allocazioneId, "allocazioneId");
        Objects.requireNonNull(scadenzaOpzione, "scadenzaOpzione");
        Objects.requireNonNull(preventivo, "preventivo");

        if (preventivo.validoFino().isAfter(scadenzaOpzione)) {
            throw new IllegalArgumentException(
                    "La validità del preventivo supera la scadenza dell'opzione sulla sala");
        }
        this.salaId = salaId;
        this.allocazioneId = allocazioneId;
        this.scadenzaOpzione = scadenzaOpzione;
        this.preventivo = preventivo;
        this.stato = StatoPrenotazione.PREVENTIVO_EMESSO;
    }

    /** RICHIESTA -> NON_DISPONIBILE*/
    public void segnaNonDisponibile() {
        if (stato == StatoPrenotazione.NON_DISPONIBILE) {
            return;
        }
        verificaStato(StatoPrenotazione.RICHIESTA, "segnaNonDisponibile");
        this.stato = StatoPrenotazione.NON_DISPONIBILE;
    }

    /** PREVENTIVO_EMESSO -> RIFIUTATA*/
    public void rifiuta() {
        if (stato == StatoPrenotazione.RIFIUTATA) {
            return;
        }
        verificaStato(StatoPrenotazione.PREVENTIVO_EMESSO, "rifiuta");
        this.stato = StatoPrenotazione.RIFIUTATA;
    }

    /** PREVENTIVO_EMESSO -> SCADUTA*/
    public void scadi() {
        if (stato == StatoPrenotazione.SCADUTA) {
            return;
        }
        verificaStato(StatoPrenotazione.PREVENTIVO_EMESSO, "scadi");
        this.stato = StatoPrenotazione.SCADUTA;
    }

    /** PREVENTIVO_EMESSO -> ACCONTO_PAGATO*/
    public void registraAcconto(OffsetDateTime adesso) {
        verificaStato(StatoPrenotazione.PREVENTIVO_EMESSO, "registraAcconto");
        if (preventivo.isScadutoAl(adesso)) {
            throw new PreventivoScadutoException(preventivo.validoFino());
        }
        this.stato = StatoPrenotazione.ACCONTO_PAGATO;
    }

    /** ACCONTO_PAGATO -> CONFERMATA*/
    public void conferma() {
        if (stato == StatoPrenotazione.CONFERMATA) {
            return;
        }
        verificaStato(StatoPrenotazione.ACCONTO_PAGATO, "conferma");
        this.stato = StatoPrenotazione.CONFERMATA;
    }

    /** ACCONTO_PAGATO -> ANNULLATA*/
    public void annulla() {
        if (stato == StatoPrenotazione.ANNULLATA) {
            return;
        }
        verificaStato(StatoPrenotazione.ACCONTO_PAGATO, "annulla");
        this.stato = StatoPrenotazione.ANNULLATA;
    }

    private void verificaStato(StatoPrenotazione atteso, String operazione) {
        if (stato != atteso) {
            throw new TransizioneStatoNonValidaException(operazione, stato);
        }
    }

    public UUID getId() { return id; }
    public Long getVersion() { return version; }
    public ClienteAziendale getCliente() { return cliente; }
    public OffsetDateTime getInizio() { return inizio; }
    public OffsetDateTime getFine() { return fine; }
    public int getNumeroPartecipanti() { return numeroPartecipanti; }
    public Set<ServizioAccessorio> getServiziAccessori() { return Collections.unmodifiableSet(serviziAccessori); }
    public StatoPrenotazione getStato() { return stato; }
    public UUID getSalaId() { return salaId; }
    public UUID getAllocazioneId() { return allocazioneId; }
    public OffsetDateTime getScadenzaOpzione() { return scadenzaOpzione; }
    public Preventivo getPreventivo() { return preventivo; }
    public OffsetDateTime getCreataIl() { return creataIl; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PrenotazioneEvento other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}