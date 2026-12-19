package br.pucminas.martelo.dominio;

import java.math.BigDecimal;
import java.util.UUID;

public record Habilitacao(UUID compradorId, UUID leilaoId, BigDecimal limiteCredito, BigDecimal comprometido,
                          StatusHabilitacao status) {

    public static Habilitacao solicitar(UUID compradorId, UUID leilaoId) {
        return new Habilitacao(compradorId, leilaoId, BigDecimal.ZERO, BigDecimal.ZERO,
                StatusHabilitacao.SOLICITADA);
    }

    public boolean aprovada() {
        return status == StatusHabilitacao.APROVADA;
    }

    public BigDecimal disponivel() {
        return limiteCredito.subtract(comprometido);
    }

    /** RN06: the lot plus the commission has to fit in what is left of the limit. */
    public boolean comporta(Arremate arremate) {
        return arremate.totalComprador().compareTo(disponivel()) <= 0;
    }

    public Habilitacao comprometer(Arremate arremate) {
        return new Habilitacao(compradorId, leilaoId, limiteCredito,
                comprometido.add(arremate.totalComprador()), status);
    }

    /** Also releases a suspended buyer and changes the limit of an approved one. */
    public Habilitacao aprovar(BigDecimal limite) {
        if (status == StatusHabilitacao.RECUSADA) {
            throw new ErroDePregao(CodigoErro.ESTADO_INVALIDO);
        }
        return new Habilitacao(compradorId, leilaoId, limite, comprometido, StatusHabilitacao.APROVADA);
    }

    public Habilitacao recusar() {
        return mudar(StatusHabilitacao.SOLICITADA, StatusHabilitacao.RECUSADA);
    }

    public Habilitacao suspender() {
        return mudar(StatusHabilitacao.APROVADA, StatusHabilitacao.SUSPENSA);
    }

    private Habilitacao mudar(StatusHabilitacao esperado, StatusHabilitacao novo) {
        if (status != esperado) {
            throw new ErroDePregao(CodigoErro.ESTADO_INVALIDO);
        }
        return new Habilitacao(compradorId, leilaoId, limiteCredito, comprometido, novo);
    }
}
