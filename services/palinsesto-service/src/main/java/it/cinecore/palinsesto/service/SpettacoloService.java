package it.cinecore.palinsesto.service;

import it.cinecore.palinsesto.entity.Spettacolo;
import it.cinecore.palinsesto.repository.SpettacoloRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class SpettacoloService {
    private final SpettacoloRepository spettacoloRepository;

    public SpettacoloService(SpettacoloRepository spettacoloRepository) {
        this.spettacoloRepository = spettacoloRepository;
    }

    @Transactional(readOnly = true)
    public Spettacolo getById(UUID spettacoloId) {
        return spettacoloRepository.findById(spettacoloId)
                .orElseThrow(() -> new SpettacoloNotFoundException(spettacoloId));
    }
}
