package br.pucminas.rango.business.regras;

import br.pucminas.rango.business.excecao.CupomInvalidoException;
import br.pucminas.rango.business.excecao.Formatos;
import br.pucminas.rango.model.Cupom;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

/** RN11: when a coupon can be used. RN12: how much it takes off the order. */
public final class PoliticaCupom {

    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    public void validar(Cupom cupom, BigDecimal subtotal, boolean clienteJaUsou, Instant agora) {
        if (!cupom.isAtivo()) {
            throw invalido(cupom, "está inativo");
        }
        if (agora.isAfter(cupom.getValidoAte())) {
            throw invalido(cupom, "expirou");
        }
        if (subtotal.compareTo(cupom.getPedidoMinimo()) < 0) {
            throw invalido(cupom, "exige subtotal mínimo de " + Formatos.reais(cupom.getPedidoMinimo()));
        }
        if (clienteJaUsou) {
            throw invalido(cupom, "já foi usado por este cliente");
        }
        if (cupom.getUsosRealizados() >= cupom.getLimiteUsos()) {
            throw invalido(cupom, "atingiu o limite de usos");
        }
    }

    public BigDecimal desconto(Cupom cupom, BigDecimal subtotal, BigDecimal taxaEntrega) {
        return switch (cupom.getTipo()) {
            case PERCENTUAL -> descontoPercentual(cupom, subtotal);
            case VALOR_FIXO -> cupom.getValor().min(subtotal);
            case FRETE_GRATIS -> taxaEntrega;
        };
    }

    private static BigDecimal descontoPercentual(Cupom cupom, BigDecimal subtotal) {
        BigDecimal desconto = subtotal.multiply(cupom.getValor()).divide(CEM, 2, RoundingMode.HALF_UP);
        BigDecimal teto = cupom.getValorMaximoDesconto();
        return teto == null ? desconto : desconto.min(teto);
    }

    private static CupomInvalidoException invalido(Cupom cupom, String motivo) {
        return new CupomInvalidoException(cupom.getCodigo(), motivo);
    }
}
