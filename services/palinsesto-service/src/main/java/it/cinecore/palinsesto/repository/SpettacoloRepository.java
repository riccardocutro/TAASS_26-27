package it.cinecore.palinsesto.repository;

import it.cinecore.palinsesto.entity.Spettacolo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface SpettacoloRepository extends JpaRepository<Spettacolo, UUID> {
}
