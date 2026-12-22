package it.cinecore.palinsesto.entity;

import jakarta.persistence.*;

import java.util.UUID;

@Entity
@Table(name = "sale")
public class Sala {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "nome", nullable = false, unique = true, length = 100)
    private String nome;

    @Column(name = "capienza", nullable = false)
    private int capienza;

    protected Sala() {
    }

    public Sala(String nome, int capienza) {
        this.nome = nome;
        this.capienza = capienza;
    }

    public UUID getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public int getCapienza() {
        return capienza;
    }
}
