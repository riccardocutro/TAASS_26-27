package it.cinecore.palinsesto.service;

public class BloccoConflictException extends RuntimeException {
    public BloccoConflictException(String message) {
        super(message);
    }
}
