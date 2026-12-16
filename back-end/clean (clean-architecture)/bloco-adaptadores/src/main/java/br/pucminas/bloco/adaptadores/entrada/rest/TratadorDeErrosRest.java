package br.pucminas.bloco.adaptadores.entrada.rest;

import com.fasterxml.jackson.core.JsonProcessingException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Section 16: format errors end here with 400 (Spring's own, such as an unreadable body, come as problem details
 * from the base class); anything unexpected with a generic 500, logged but without details for the client.
 * Business failures never get here: the presenters answer them.
 */
@RestControllerAdvice
public class TratadorDeErrosRest extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(TratadorDeErrosRest.class);

    @ExceptionHandler(Entradas.EntradaInvalida.class)
    ResponseEntity<ProblemDetail> entradaInvalida(Entradas.EntradaInvalida e) {
        return Problemas.de(HttpStatus.BAD_REQUEST, "entrada-invalida", e.getMessage());
    }

    @ExceptionHandler(JsonProcessingException.class)
    ResponseEntity<ProblemDetail> jsonInvalido(JsonProcessingException e) {
        return Problemas.de(HttpStatus.BAD_REQUEST, "entrada-invalida", "Corpo da requisição inválido");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ProblemDetail> argumentoInvalido(IllegalArgumentException e) {
        return Problemas.de(HttpStatus.BAD_REQUEST, "entrada-invalida", e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> inesperado(Exception e) {
        LOG.error("erro inesperado", e);
        return Problemas.de(HttpStatus.INTERNAL_SERVER_ERROR, "erro-interno", "Erro inesperado. Tente de novo.");
    }
}
