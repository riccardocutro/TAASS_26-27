package it.cinecore.biglietteria.controller;

import it.cinecore.biglietteria.service.OrdineNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientResponseException;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@RestControllerAdvice
public class ControllerExceptionHandler {

    public record ErrorBody(OffsetDateTime timestamp, int status, String error, String message) {}

    @ExceptionHandler(OrdineNotFoundException.class)
    public ResponseEntity<ErrorBody> handleNotFound(OrdineNotFoundException ex) {
        return buildResponse(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorBody> handleBadRequest(IllegalArgumentException ex) {
        return buildResponse(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorBody> handleConflict(IllegalStateException ex) {
        return buildResponse(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorBody> handleValidation(MethodArgumentNotValidException ex) {
        String messaggio = ex.getBindingResult().getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .findFirst()
                .orElse("Richiesta non valida");
        return buildResponse(HttpStatus.BAD_REQUEST, messaggio);
    }

    @ExceptionHandler(RestClientResponseException.class)
    public ResponseEntity<ErrorBody> handlePalinsestoError(RestClientResponseException ex) {
        HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
        if (status == null) {
            status = HttpStatus.BAD_GATEWAY;
        }
        String dettaglio = ex.getResponseBodyAsString();
        String messaggio = (dettaglio != null && !dettaglio.isBlank())
                ? "Errore da palinsesto-service: " + dettaglio
                : "Errore da palinsesto-service: " + ex.getStatusText();
        return buildResponse(status, messaggio);
    }

    private ResponseEntity<ErrorBody> buildResponse(HttpStatus status, String message) {
        return ResponseEntity.status(status)
                .body(new ErrorBody(OffsetDateTime.now(ZoneOffset.UTC), status.value(), status.getReasonPhrase(), message));
    }
}