package it.cinecore.eventi.client;

import java.util.UUID;

public record SalaDisponibile(UUID salaId, String nome, int capienza, boolean richiedeRiallocazione) {
}