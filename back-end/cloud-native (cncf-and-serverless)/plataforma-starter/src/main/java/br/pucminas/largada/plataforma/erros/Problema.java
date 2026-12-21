package br.pucminas.largada.plataforma.erros;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

import java.net.URI;

import java.util.LinkedHashMap;
import java.util.Map;

/** A refusal that becomes Problem Details (RFC 9457), with a type the client can test. */
public class Problema extends RuntimeException {

    private final HttpStatus status;
    private final String tipo;
    private final Map<String, Object> propriedades = new LinkedHashMap<>();

    public Problema(HttpStatus status, String tipo, String detalhe) {
        super(detalhe);
        this.status = status;
        this.tipo = tipo;
    }

    public static Problema naoEncontrado(String detalhe) {
        return new Problema(HttpStatus.NOT_FOUND, "nao-encontrado", detalhe);
    }

    public static Problema conflito(String tipo, String detalhe) {
        return new Problema(HttpStatus.CONFLICT, tipo, detalhe);
    }

    public Problema com(String nome, Object valor) {
        propriedades.put(nome, valor);
        return this;
    }

    /** The response, for handlers of exceptions that belong to a domain without Spring. */
    public ResponseEntity<ProblemDetail> resposta() {
        ProblemDetail corpo = ProblemDetail.forStatusAndDetail(status, getMessage());
        corpo.setType(URI.create("/problemas/" + tipo));
        propriedades.forEach(corpo::setProperty);
        ResponseEntity.BodyBuilder resposta = ResponseEntity.status(status);
        Object espera = propriedades.get("retryAfter");
        if (espera != null) {
            resposta.header(HttpHeaders.RETRY_AFTER, espera.toString());
        }
        return resposta.body(corpo);
    }

    public HttpStatus status() {
        return status;
    }

    public String tipo() {
        return tipo;
    }

    public Map<String, Object> propriedades() {
        return Map.copyOf(propriedades);
    }
}
