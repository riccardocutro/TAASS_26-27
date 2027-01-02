package it.cinecore.biglietteria.service;

import it.cinecore.biglietteria.dto.BloccoPostiResponse;
import it.cinecore.biglietteria.dto.CreaBloccoPostiRequest;
import it.cinecore.biglietteria.dto.CreaOrdineRequest;
import it.cinecore.biglietteria.dto.OrdineBigliettoResponse;
import it.cinecore.biglietteria.dto.SpettacoloRiepilogo;
import it.cinecore.biglietteria.entity.OrdineBiglietto;
import it.cinecore.biglietteria.entity.StatoOrdine;
import it.cinecore.biglietteria.repository.OrdineBigliettoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

@Service
public class OrdineBigliettoService {

    private final OrdineBigliettoRepository repository;
    private final PalinsestoClient palinsestoClient;

    public OrdineBigliettoService(OrdineBigliettoRepository repository, PalinsestoClient palinsestoClient) {
        this.repository = repository;
        this.palinsestoClient = palinsestoClient;
    }

    @Transactional
    public OrdineBigliettoResponse creaOrdine(CreaOrdineRequest request) {
        Optional<OrdineBiglietto> esistente = repository.findByIdempotencyKey(request.idempotencyKey());
        if (esistente.isPresent()) {
            return OrdineBigliettoResponse.from(esistente.get());
        }

        SpettacoloRiepilogo spettacolo = palinsestoClient.getSpettacolo(request.spettacoloId());
        if (!"PROGRAMMATO".equals(spettacolo.stato())) {
            throw new IllegalStateException("Spettacolo non prenotabile nello stato " + spettacolo.stato());
        }

        int prezzoUnitario = spettacolo.prezzoBaseCentesimi();
        int totale = prezzoUnitario * request.posti().size();
        OffsetDateTime adesso = OffsetDateTime.now(ZoneOffset.UTC);

        OrdineBiglietto ordine = OrdineBiglietto.nuovoOrdine(
                request.userId(),
                request.spettacoloId(),
                request.idempotencyKey(),
                totale,
                adesso
        );
        for (CreaOrdineRequest.PostoRichiesto posto : request.posti()) {
            ordine.aggiungiBiglietto(posto.postoId(), posto.codicePosto(), prezzoUnitario);
        }

        CreaBloccoPostiRequest bloccoReq = new CreaBloccoPostiRequest(
                request.userId(),
                request.posti().stream().map(CreaOrdineRequest.PostoRichiesto::postoId).toList()
        );
        BloccoPostiResponse blocco = palinsestoClient.creaBloccoPosti(
                request.spettacoloId(),
                ordine.getId(),
                bloccoReq
        );
        ordine.registraBlocco(
                blocco.bloccoId(),
                blocco.scadeIl().atOffset(ZoneOffset.UTC),
                adesso
        );
        return OrdineBigliettoResponse.from(repository.save(ordine));
    }
    @Transactional(readOnly = true)
    public OrdineBigliettoResponse getById(UUID ordineId) {
        OrdineBiglietto ordine = repository.findById(ordineId)
                .orElseThrow(() -> new OrdineNotFoundException(ordineId));
        return OrdineBigliettoResponse.from(ordine);
    }

    @Transactional
    public OrdineBigliettoResponse confermaOrdine(UUID ordineId) {
        OrdineBiglietto ordine = repository.findById(ordineId)
                .orElseThrow(() -> new OrdineNotFoundException(ordineId));
        if (ordine.getStato() == StatoOrdine.CONFERMATO) {
            return OrdineBigliettoResponse.from(ordine);
        }
        OffsetDateTime adesso = OffsetDateTime.now(ZoneOffset.UTC);
        ordine.segnaPagato(adesso);
        if (ordine.getBloccoId() != null) {
            palinsestoClient.confermaBloccoPosti(ordine.getBloccoId());
        }
        ordine.conferma(adesso);
        return OrdineBigliettoResponse.from(repository.save(ordine));
    }

    @Transactional
    public OrdineBigliettoResponse annullaOrdine(UUID ordineId) {
        OrdineBiglietto ordine = repository.findById(ordineId)
                .orElseThrow(() -> new OrdineNotFoundException(ordineId));
        if (ordine.getStato() == StatoOrdine.ANNULLATO || ordine.getStato() == StatoOrdine.SCADUTO) {
            return OrdineBigliettoResponse.from(ordine);
        }
        OffsetDateTime adesso = OffsetDateTime.now(ZoneOffset.UTC);
        ordine.annulla(adesso);
        if (ordine.getBloccoId() != null) {
            palinsestoClient.rilasciaBloccoPosti(ordine.getBloccoId());
        }
        return OrdineBigliettoResponse.from(repository.save(ordine));
    }
}