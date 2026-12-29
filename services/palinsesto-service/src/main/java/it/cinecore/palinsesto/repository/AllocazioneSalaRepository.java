package it.cinecore.palinsesto.repository;

import it.cinecore.palinsesto.entity.AllocazioneSala;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface AllocazioneSalaRepository extends JpaRepository<AllocazioneSala, UUID> {

    Optional<AllocazioneSala> findByIdempotencyKey(UUID idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM AllocazioneSala a WHERE a.id = :id")
    Optional<AllocazioneSala> findByIdForUpdate(@Param("id") UUID id);
}