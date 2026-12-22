package it.cinecore.palinsesto.controller;

import it.cinecore.palinsesto.dto.SpettacoloRiepilogo;
import it.cinecore.palinsesto.service.SpettacoloService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/internal/palinsesto")
public class PalinsestoInternalController {
    private final SpettacoloService spettacoloService;

    public PalinsestoInternalController(SpettacoloService spettacoloService) {
        this.spettacoloService = spettacoloService;
    }

    @GetMapping("/spettacoli/{spettacoloId}")
    public SpettacoloRiepilogo getSpettacolo(@PathVariable UUID spettacoloId) {
        return SpettacoloRiepilogo.from(spettacoloService.getById(spettacoloId));
    }
}
