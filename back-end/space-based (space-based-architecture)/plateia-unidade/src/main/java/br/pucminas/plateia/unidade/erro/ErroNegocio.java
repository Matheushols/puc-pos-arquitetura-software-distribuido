package br.pucminas.plateia.unidade.erro;

import org.springframework.http.HttpStatus;

import java.util.Map;

/** A refusal with its HTTP status and Problem Details fields (section 16). */
public class ErroNegocio extends RuntimeException {

    private final HttpStatus status;
    private final String tipo;
    private final String titulo;
    private final Map<String, Object> extras;

    public ErroNegocio(HttpStatus status, String tipo, String titulo, String detalhe, Map<String, Object> extras) {
        super(detalhe);
        this.status = status;
        this.tipo = tipo;
        this.titulo = titulo;
        this.extras = Map.copyOf(extras);
    }

    public ErroNegocio(HttpStatus status, String tipo, String titulo, String detalhe) {
        this(status, tipo, titulo, detalhe, Map.of());
    }

    public HttpStatus status() {
        return status;
    }

    public String tipo() {
        return tipo;
    }

    public String titulo() {
        return titulo;
    }

    public Map<String, Object> extras() {
        return extras;
    }
}
