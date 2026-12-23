package it.cinecore.palinsesto.repository;

import it.cinecore.palinsesto.entity.BloccoPosti;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface BloccoPostiRepository extends JpaRepository<BloccoPosti, UUID> {
    Optional<BloccoPosti> findBySpettacoloIdAndIdempotencyKey(UUID spettacoloId, String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM BloccoPosti b WHERE b.id = :id")
    Optional<BloccoPosti> findByIdForUpdate(@Param("id") UUID id);
}
