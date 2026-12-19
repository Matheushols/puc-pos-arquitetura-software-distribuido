package br.pucminas.martelo.dominio;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** {@code codigo} is the public identifier ("le_9a1"): the id never leaves the server. */
public record Leilao(UUID id, String codigo, String nome, Instant inicio, BigDecimal comissaoPercentual,
                     StatusLeilao status) {

    public Leilao iniciar() {
        exigirNaoEncerrado();
        return comStatus(StatusLeilao.EM_ANDAMENTO);
    }

    public Leilao encerrar() {
        exigirNaoEncerrado();
        return comStatus(StatusLeilao.ENCERRADO);
    }

    private void exigirNaoEncerrado() {
        if (status == StatusLeilao.ENCERRADO) {
            throw new ErroDePregao(CodigoErro.ESTADO_INVALIDO);
        }
    }

    private Leilao comStatus(StatusLeilao novo) {
        return new Leilao(id, codigo, nome, inicio, comissaoPercentual, novo);
    }
}
