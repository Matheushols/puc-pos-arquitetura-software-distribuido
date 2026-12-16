package br.pucminas.bloco.adaptadores.entrada.rest;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

import java.net.URI;
import java.util.Map;

/** Errors as RFC 9457 problem details, with a short type such as {@code competencia-ja-fechada}. */
public final class Problemas {

    private Problemas() {
    }

    public static ResponseEntity<ProblemDetail> de(HttpStatus status, String tipo, String detalhe) {
        return de(status, tipo, detalhe, Map.of());
    }

    public static ResponseEntity<ProblemDetail> de(HttpStatus status, String tipo, String detalhe,
                                                   Map<String, Object> extras) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setType(URI.create("https://bloco.exemplo/problemas/" + tipo));
        problema.setTitle(tipo);
        extras.forEach(problema::setProperty);
        return ResponseEntity.status(status).body(problema);
    }
}
