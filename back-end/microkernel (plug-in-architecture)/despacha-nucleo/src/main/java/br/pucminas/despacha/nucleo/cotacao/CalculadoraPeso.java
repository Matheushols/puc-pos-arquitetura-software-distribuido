package br.pucminas.despacha.nucleo.cotacao;

import br.pucminas.despacha.nucleo.erros.PacoteForaDosLimitesException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.stream.IntStream;

/** RN01 to RN03: general limits, cubed weight and chargeable weight. */
public class CalculadoraPeso {

    private final ParametrosCotacao parametros;

    public CalculadoraPeso(ParametrosCotacao parametros) {
        this.parametros = parametros;
    }

    public PesoCalculado calcular(SolicitacaoCotacao solicitacao) {
        validarLimites(solicitacao);
        BigDecimal cubado = pesoCubado(solicitacao.comprimentoCm(), solicitacao.larguraCm(), solicitacao.alturaCm());
        return new PesoCalculado(cubado, pesoTaxado(solicitacao.pesoRealKg(), cubado));
    }

    /** RN02: length x width x height / cubing factor. */
    BigDecimal pesoCubado(int comprimento, int largura, int altura) {
        BigDecimal volume = BigDecimal.valueOf((long) comprimento * largura * altura);
        return volume.divide(parametros.fatorCubagem(), 2, RoundingMode.HALF_UP);
    }

    /** RN03: the larger of real and cubed weight, rounded up to the next multiple of 0.5 kg. */
    BigDecimal pesoTaxado(BigDecimal pesoReal, BigDecimal pesoCubado) {
        BigDecimal maior = pesoReal.max(pesoCubado);
        BigDecimal passo = parametros.arredondamentoPesoKg();
        return maior.divide(passo, 0, RoundingMode.CEILING).multiply(passo).setScale(2, RoundingMode.UNNECESSARY);
    }

    private void validarLimites(SolicitacaoCotacao solicitacao) {
        BigDecimal peso = solicitacao.pesoRealKg();
        if (peso == null || peso.signum() <= 0 || peso.compareTo(parametros.pesoMaximoKg()) > 0) {
            throw new PacoteForaDosLimitesException("O peso real precisa ser maior que 0 e no máximo %s kg."
                    .formatted(parametros.pesoMaximoKg().toPlainString()));
        }
        boolean ladoForaDoLimite = IntStream.of(solicitacao.comprimentoCm(), solicitacao.larguraCm(), solicitacao.alturaCm())
                .anyMatch(lado -> lado < parametros.ladoMinimoCm() || lado > parametros.ladoMaximoCm());
        if (ladoForaDoLimite) {
            throw new PacoteForaDosLimitesException("Cada lado precisa ter entre %d e %d cm."
                    .formatted(parametros.ladoMinimoCm(), parametros.ladoMaximoCm()));
        }
        if (solicitacao.valorPedido() == null || solicitacao.valorPedido().signum() <= 0) {
            throw new PacoteForaDosLimitesException("O valor do pedido precisa ser maior que zero.");
        }
    }
}
