package it.cinecore.palinsesto.controller;

import it.cinecore.palinsesto.dto.*;
import it.cinecore.palinsesto.service.BloccoPostiService;
import it.cinecore.palinsesto.service.SpettacoloService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/internal/palinsesto")
public class PalinsestoInternalController {
    private final SpettacoloService spettacoloService;
    private final BloccoPostiService  bloccoPostiService;

    public PalinsestoInternalController(SpettacoloService spettacoloService, BloccoPostiService bloccoPostiService) {
        this.spettacoloService = spettacoloService;
        this.bloccoPostiService = bloccoPostiService;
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

}
