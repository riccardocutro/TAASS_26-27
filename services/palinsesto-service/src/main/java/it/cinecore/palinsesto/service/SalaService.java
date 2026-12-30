package it.cinecore.palinsesto.service;

import it.cinecore.palinsesto.entity.Sala;
import it.cinecore.palinsesto.repository.AllocazioneQueryRepository;
import it.cinecore.palinsesto.repository.AllocazioneQueryRepository.SalaRow;
import it.cinecore.palinsesto.repository.SalaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@Service
public class SalaService {

    private final SalaRepository salaRepository;
    private final AllocazioneQueryRepository allocazioneQueryRepository;
    private final JdbcClient jdbcClient;

    public SalaService(
            SalaRepository salaRepository,
            AllocazioneQueryRepository allocazioneQueryRepository,
            JdbcClient jdbcClient
    ) {
        this.salaRepository = salaRepository;
        this.allocazioneQueryRepository = allocazioneQueryRepository;
        this.jdbcClient = jdbcClient;
    }

    @Transactional(readOnly = true)
    public List<SalaRow> trovaTutte() {
        return allocazioneQueryRepository.findAllSaleOrderByCapienza();
    }

    @Transactional
    public Sala creaSala(String nomeRaw, int numeroFile, int postiPerFila) {
        String nome = nomeRaw.trim();
        if (salaRepository.existsByNome(nome)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Esiste già una sala chiamata '" + nome + "'");
        }

        // capienza calcolata dal server: resta sempre allineata alla tabella posti
        Sala sala = salaRepository.saveAndFlush(new Sala(nome, numeroFile * postiPerFila));
        for (int f = 0; f < numeroFile; f++) {
            String fila = String.valueOf((char) ('A' + f));
            for (int numero = 1; numero <= postiPerFila; numero++) {
                UUID postoId = UUID.nameUUIDFromBytes(
                        (sala.getId() + ":" + fila + ":" + numero).getBytes(StandardCharsets.UTF_8)
                );
                jdbcClient.sql("INSERT INTO posti (id, sala_id, fila, numero) VALUES (:id, :salaId, :fila, :numero)")
                        .param("id", postoId)
                        .param("salaId", sala.getId())
                        .param("fila", fila)
                        .param("numero", numero)
                        .update();
            }
        }
        return sala;
    }
}
