package it.cinecore.eventi.exception;

public class PalinsestoNonDisponibileException extends RuntimeException {

    public PalinsestoNonDisponibileException(String messaggio, Throwable causa) {
        super(messaggio, causa);
    }
}