package it.cinecore.palinsesto.controller;

import it.cinecore.palinsesto.dto.*;
import it.cinecore.palinsesto.service.AllocazioneSalaService;
import it.cinecore.palinsesto.service.BloccoPostiService;
import it.cinecore.palinsesto.service.SpettacoloService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/internal/palinsesto")
public class PalinsestoInternalController {
    private final SpettacoloService spettacoloService;
    private final BloccoPostiService  bloccoPostiService;
    private final AllocazioneSalaService allocazioneSalaService;

    public PalinsestoInternalController(SpettacoloService spettacoloService,
                                        BloccoPostiService bloccoPostiService,
                                        AllocazioneSalaService allocazioneSalaService) {
        this.spettacoloService = spettacoloService;
        this.bloccoPostiService = bloccoPostiService;
        this.allocazioneSalaService = allocazioneSalaService;
    }

    @GetMapping("/spettacoli/{spettacoloId}")
    public SpettacoloRiepilogo getSpettacolo(@PathVariable UUID spettacoloId) {
        return SpettacoloRiepilogo.from(spettacoloService.getById(spettacoloId));
    }

    @GetMapping("/spettacoli/{spettacoloId}/posti")
    public MappaPostiResponse getPosti(@PathVariable UUID spettacoloId) {
        return bloccoPostiService.getPostiSpettacolo(spettacoloId);
    }

    @PostMapping("/spettacoli/{spettacoloId}/blocchi-posti")
    public ResponseEntity<BloccoPostiResponse> creaBlocco(
            @PathVariable UUID spettacoloId,
            @RequestHeader("Idempotency-Key") UUID idempotencyKey,
            @Valid @RequestBody CreaBloccoPostiRequest request
    ) {
        BloccoPostiResponse response = bloccoPostiService.creaBlocco(
                spettacoloId,
                idempotencyKey.toString(),
                request
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/blocchi-posti/{bloccoId}/conferma")
    public BloccoPostiResponse confermaBlocco(@PathVariable UUID bloccoId) {
        return bloccoPostiService.confermaBlocco(bloccoId);
    }

    @DeleteMapping("/blocchi-posti/{bloccoId}")
    public ResponseEntity<Void> rilasciaBlocco(@PathVariable UUID bloccoId) {
        bloccoPostiService.rilasciaBlocco(bloccoId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/sale/disponibili")
    public List<SalaDisponibile> getSaleDisponibili(
            @RequestParam Instant inizio,
            @RequestParam Instant fine,
            @RequestParam(required = false) Integer capienzaMin
    ) {
        return allocazioneSalaService.trovaSaleDisponibili(inizio, fine, capienzaMin);
    }

    @PostMapping("/allocazioni-sala")
    public ResponseEntity<AllocazioneSalaResponse> creaAllocazione(
            @RequestHeader("Idempotency-Key") UUID idempotencyKey,
            @Valid @RequestBody CreaAllocazioneSalaRequest request
    ) {
        AllocazioneSalaResponse response = allocazioneSalaService.creaAllocazione(idempotencyKey, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/allocazioni-sala/{allocazioneId}/conferma")
    public AllocazioneSalaResponse confermaAllocazione(@PathVariable UUID allocazioneId) {
        return allocazioneSalaService.confermaAllocazione(allocazioneId);
    }

    @DeleteMapping("/allocazioni-sala/{allocazioneId}")
    public ResponseEntity<Void> rilasciaAllocazione(@PathVariable UUID allocazioneId) {
        allocazioneSalaService.rilasciaAllocazione(allocazioneId);
        return ResponseEntity.noContent().build();
    }

}
