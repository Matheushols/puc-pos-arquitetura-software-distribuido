package br.pucminas.rango.business.regras;

import br.pucminas.rango.business.excecao.RegraNegocioException;
import br.pucminas.rango.model.Pedido;
import br.pucminas.rango.model.StatusPedido;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;

/** RN19: which orders can be rated. RN20: the restaurant's running average. */
public final class PoliticaAvaliacao {

    private static final int NOTA_MINIMA = 1;
    private static final int NOTA_MAXIMA = 5;
    private static final int COMENTARIO_MAXIMO = 500;

    private final Duration prazo;

    public PoliticaAvaliacao(Duration prazo) {
        this.prazo = prazo;
    }

    public void validar(Pedido pedido, boolean jaAvaliado, int nota, String comentario, Instant agora) {
        if (pedido.getStatus() != StatusPedido.ENTREGUE) {
            throw new RegraNegocioException("Só pedidos entregues podem ser avaliados.");
        }
        if (jaAvaliado) {
            throw new RegraNegocioException("Este pedido já foi avaliado.");
        }
        if (agora.isAfter(pedido.getEntregueEm().plus(prazo))) {
            throw new RegraNegocioException("O prazo de %d dias para avaliar este pedido terminou."
                    .formatted(prazo.toDays()));
        }
        if (nota < NOTA_MINIMA || nota > NOTA_MAXIMA) {
            throw new RegraNegocioException("A nota deve ser um inteiro de %d a %d.".formatted(NOTA_MINIMA, NOTA_MAXIMA));
        }
        if (comentario != null && comentario.length() > COMENTARIO_MAXIMO) {
            throw new RegraNegocioException("O comentário deve ter até %d caracteres.".formatted(COMENTARIO_MAXIMO));
        }
    }

    public BigDecimal novaMedia(BigDecimal mediaAtual, int totalAvaliacoes, int nota) {
        BigDecimal soma = mediaAtual.multiply(BigDecimal.valueOf(totalAvaliacoes)).add(BigDecimal.valueOf(nota));
        return soma.divide(BigDecimal.valueOf(totalAvaliacoes + 1L), 1, RoundingMode.HALF_UP);
    }
}
