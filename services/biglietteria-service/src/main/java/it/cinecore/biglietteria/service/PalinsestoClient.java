package it.cinecore.biglietteria.service;

import it.cinecore.biglietteria.dto.BloccoPostiResponse;
import it.cinecore.biglietteria.dto.CreaBloccoPostiRequest;
import it.cinecore.biglietteria.dto.SpettacoloRiepilogo;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.UUID;

@Component
public class PalinsestoClient {

    private final RestClient palinsestoRestClient;

    public PalinsestoClient(RestClient palinsestoRestClient) {
        this.palinsestoRestClient = palinsestoRestClient;
    }

    public SpettacoloRiepilogo getSpettacolo(UUID spettacoloId) {
        return palinsestoRestClient.get()
                .uri("/internal/palinsesto/spettacoli/{spettacoloId}", spettacoloId)
                .retrieve()
                .body(SpettacoloRiepilogo.class);
    }
    public BloccoPostiResponse creaBloccoPosti(UUID spettacoloId, UUID idempotencyKey, CreaBloccoPostiRequest request) {
        return palinsestoRestClient.post()
                .uri("/internal/palinsesto/spettacoli/{spettacoloId}/blocchi-posti", spettacoloId)
                .header("Idempotency-Key", idempotencyKey.toString())
                .body(request)
                .retrieve()
                .body(BloccoPostiResponse.class);
    }
    public void confermaBloccoPosti(UUID bloccoId) {
        palinsestoRestClient.put()
                .uri("/internal/palinsesto/blocchi-posti/{bloccoId}/conferma", bloccoId)
                .retrieve()
                .toBodilessEntity();
    }

    public void rilasciaBloccoPosti(UUID bloccoId) {
        palinsestoRestClient.delete()
                .uri("/internal/palinsesto/blocchi-posti/{bloccoId}", bloccoId)
                .retrieve()
                .toBodilessEntity();
    }
}