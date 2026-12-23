package it.cinecore.palinsesto.repository;

import it.cinecore.palinsesto.entity.BloccoPostiDettaglio;
import it.cinecore.palinsesto.entity.BloccoPostiDettaglioId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface BloccoPostiDettaglioRepository
        extends JpaRepository<BloccoPostiDettaglio, BloccoPostiDettaglioId> {

    @Query("SELECT d.postoId FROM BloccoPostiDettaglio d WHERE d.bloccoId = :bloccoId ORDER BY d.postoId")
    List<UUID> findPostiIdsByBloccoId(@Param("bloccoId") UUID bloccoId);

    @Modifying
    @Query("UPDATE BloccoPostiDettaglio d SET d.attivo = false WHERE d.bloccoId = :bloccoId")
    int disattivaByBloccoId(@Param("bloccoId") UUID bloccoId);
}
