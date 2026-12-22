package it.cinecore.palinsesto.controller;

import it.cinecore.palinsesto.service.SpettacoloNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.UUID;

@RestControllerAdvice
public class ControllerExceptionHandler {
    @ExceptionHandler(SpettacoloNotFoundException.class)
    public ProblemDetail handleNotFound(SpettacoloNotFoundException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        pd.setTitle("Spettacolo non trovato");
        return pd;
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        String detail = UUID.class.equals(ex.getRequiredType())
                ? "Il parametro '" + ex.getName() + "' deve essere un UUID valido"
                : "Valore non valido per il parametro '" + ex.getName() + "'";
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
        pd.setTitle("Parametro non valido");
        return pd;
    }
}
