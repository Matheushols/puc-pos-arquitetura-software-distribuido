package br.pucminas.largada.inscricoes.dominio;

import java.math.BigDecimal;
import java.time.Instant;

public record Lote(String nome, BigDecimal preco, Instant ate, Integer ateQuantidade) {

    /** RN03: the lot holds before its date and while fewer than its quantity were sold. */
    boolean valePara(Instant agora, int vendidasAntes) {
        return (ate == null || agora.isBefore(ate)) && (ateQuantidade == null || vendidasAntes < ateQuantidade);
    }
}
