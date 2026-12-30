package it.cinecore.biglietteria.controller;

import it.cinecore.biglietteria.dto.CreaOrdineRequest;
import it.cinecore.biglietteria.dto.OrdineBigliettoResponse;
import it.cinecore.biglietteria.service.OrdineBigliettoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/biglietteria/ordini")
public class OrdineBigliettoController {

    private final OrdineBigliettoService service;

    public OrdineBigliettoController(OrdineBigliettoService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrdineBigliettoResponse creaOrdine(@Valid @RequestBody CreaOrdineRequest request) {
        return service.creaOrdine(request);
    }
}