package it.cinecore.biglietteria.repository;

import it.cinecore.biglietteria.entity.OrdineBiglietto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface OrdineBigliettoRepository extends JpaRepository<OrdineBiglietto, UUID> {
    Optional<OrdineBiglietto> findByIdempotencyKey(String idempotencyKey);
}