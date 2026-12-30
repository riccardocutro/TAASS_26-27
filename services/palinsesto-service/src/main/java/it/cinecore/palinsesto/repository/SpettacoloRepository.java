package it.cinecore.palinsesto.repository;

import it.cinecore.palinsesto.entity.Spettacolo;
import it.cinecore.palinsesto.entity.StatoSpettacolo;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SpettacoloRepository extends JpaRepository<Spettacolo, UUID> {
    List<Spettacolo> findByStatoOrderByInizioAscIdAsc(StatoSpettacolo stato);
    List<Spettacolo> findBySalaIdAndStato(UUID salaId, StatoSpettacolo stato);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Spettacolo s WHERE s.id = :id")
    Optional<Spettacolo> findByIdForUpdate(@Param("id") UUID id);
}
