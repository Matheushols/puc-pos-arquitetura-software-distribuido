package br.pucminas.bloco.adaptadores.entrada.rest;

import br.pucminas.bloco.casosdeuso.comum.SaidaComum;
import br.pucminas.bloco.entidades.Dinheiro;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Base of the JSON presenters: one per request, it keeps the HTTP response the use case led to. The controller
 * returns {@link #resposta()} after the use case ends.
 */
public abstract class ApresentadorJson implements SaidaComum {

    private ResponseEntity<?> resposta;

    protected void responder(ResponseEntity<?> resposta) {
        this.resposta = resposta;
    }

    protected void responder(HttpStatus status, Object corpo) {
        this.resposta = ResponseEntity.status(status).body(corpo);
    }

    protected void problema(HttpStatus status, String tipo, String detalhe) {
        this.resposta = Problemas.de(status, tipo, detalhe);
    }

    @Override
    public void acessoNegado() {
        problema(HttpStatus.FORBIDDEN, "acesso-negado", "Você não tem permissão para esta operação");
    }

    @Override
    public void naoEncontrado(String recurso) {
        problema(HttpStatus.NOT_FOUND, "nao-encontrado", "Não encontrado: " + recurso);
    }

    public ResponseEntity<?> resposta() {
        if (resposta == null) throw new IllegalStateException("o caso de uso não chamou o apresentador");
        return resposta;
    }

    /** Amounts go out as numbers with two decimals: 730.72, 18600.00. */
    protected static BigDecimal valor(Dinheiro dinheiro) {
        return dinheiro == null ? null : dinheiro.valor().setScale(2, RoundingMode.UNNECESSARY);
    }
}
