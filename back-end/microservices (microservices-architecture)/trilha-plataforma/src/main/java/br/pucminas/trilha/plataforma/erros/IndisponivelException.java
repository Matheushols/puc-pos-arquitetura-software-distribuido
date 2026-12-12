package br.pucminas.trilha.plataforma.erros;

import java.time.Duration;

/** Something this service depends on did not answer in time: 503 with Retry-After (section 18). */
public class IndisponivelException extends RuntimeException {

    private final Duration tenteEm;

    public IndisponivelException(String mensagem, Duration tenteEm) {
        super(mensagem);
        this.tenteEm = tenteEm;
    }

    public Duration tenteEm() {
        return tenteEm;
    }
}
