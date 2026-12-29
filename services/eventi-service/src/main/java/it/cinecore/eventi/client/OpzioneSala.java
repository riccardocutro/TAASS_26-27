package it.cinecore.eventi.client;

import java.time.OffsetDateTime;
import java.util.UUID;

public record OpzioneSala(UUID allocazioneId, UUID salaId, OffsetDateTime scadeIl) {
}