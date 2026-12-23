package it.cinecore.eventi.exception;

/**
 * Base delle eccezioni di dominio di eventi-service: violazioni di regole di business,
 * non errori tecnici.
 */
public abstract class DominioException extends RuntimeException {

    protected DominioException(String messaggio) {
        super(messaggio);
    }
}
