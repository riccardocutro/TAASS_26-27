package it.cinecore.palinsesto.repository;

import it.cinecore.palinsesto.entity.Posto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface PostoRepository extends JpaRepository<Posto, UUID> {
    List<Posto> findAllByIdInAndSalaId(Collection<UUID> ids, UUID salaId);
}