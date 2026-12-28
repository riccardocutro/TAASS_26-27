package it.cinecore.eventi.repository;

import it.cinecore.eventi.entity.PrenotazioneEvento;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface PrenotazioneEventoRepository extends JpaRepository<PrenotazioneEvento, UUID> {
}