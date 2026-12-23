package it.cinecore.palinsesto.entity;

import jakarta.persistence.*;

import java.util.UUID;

@Entity
@Table(name = "posti")
public class Posto {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "sala_id", nullable = false)
    private UUID salaId;

    @Column(name = "fila", nullable = false, length = 10)
    private String fila;

    @Column(name = "numero", nullable = false)
    private int numero;

    protected Posto() {
    }

    public UUID getId() { return id; }
    public UUID getSalaId() { return salaId; }
    public String getFila() { return fila; }
    public int getNumero() { return numero; }
}
