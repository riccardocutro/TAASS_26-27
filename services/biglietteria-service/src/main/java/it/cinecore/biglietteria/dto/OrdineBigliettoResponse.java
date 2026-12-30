package it.cinecore.biglietteria.dto;

import it.cinecore.biglietteria.entity.OrdineBiglietto;
import it.cinecore.biglietteria.entity.StatoOrdine;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record OrdineBigliettoResponse(
        UUID id,
        UUID userId,
        UUID spettacoloId,
        UUID bloccoId,
        StatoOrdine stato,
        int totaleCentesimi,
        OffsetDateTime creatoIl,
        OffsetDateTime scadeIl,
        List<BigliettoDto> biglietti
) {
    public record BigliettoDto(
            UUID id,
            UUID postoId,
            String codicePosto,
            int prezzoCentesimi
    ) {}

    public static OrdineBigliettoResponse from(OrdineBiglietto o) {
        return new OrdineBigliettoResponse(
                o.getId(),
                o.getUserId(),
                o.getSpettacoloId(),
                o.getBloccoId(),
                o.getStato(),
                o.getTotaleCentesimi(),
                o.getCreatoIl(),
                o.getScadeIl(),
                o.getBiglietti().stream()
                        .map(b -> new BigliettoDto(b.getId(), b.getPostoId(), b.getCodicePosto(), b.getPrezzoCentesimi()))
                        .toList()
        );
    }
}