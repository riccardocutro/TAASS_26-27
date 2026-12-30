package it.cinecore.palinsesto.repository;


import it.cinecore.palinsesto.entity.Sala;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface SalaRepository extends JpaRepository<Sala, UUID> {
    boolean existsByNome(String nome);
}
