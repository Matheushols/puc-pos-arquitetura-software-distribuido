package br.pucminas.despacha.nucleo.cotacao;

import br.pucminas.despacha.nucleo.dominio.OpcaoFrete;
import br.pucminas.despacha.nucleo.dominio.RegraFreteGratis;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * RN13: when the order reaches the store's minimum, the cheapest option of the allowed modality costs 0.00.
 * The original price is kept in {@code precoOriginal}.
 */
public class AplicadorFreteGratis {

    public List<OpcaoFrete> aplicar(List<OpcaoFrete> opcoes, Optional<RegraFreteGratis> regra, BigDecimal valorPedido) {
        if (regra.isEmpty() || !regra.get().valePara(valorPedido)) {
            return opcoes;
        }
        Optional<OpcaoFrete> escolhida = opcoes.stream()
                .filter(opcao -> regra.get().modalidade().permite(opcao.modalidade()))
                .min(OrdenadorOpcoes.ORDEM);
        if (escolhida.isEmpty()) {
            return opcoes;
        }
        List<OpcaoFrete> resultado = new ArrayList<>(opcoes);
        resultado.set(opcoes.indexOf(escolhida.get()), escolhida.get().gratuita());
        return List.copyOf(resultado);
    }
}
