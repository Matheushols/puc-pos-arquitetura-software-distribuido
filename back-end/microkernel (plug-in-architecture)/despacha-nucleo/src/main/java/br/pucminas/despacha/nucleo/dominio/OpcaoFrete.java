package br.pucminas.despacha.nucleo.dominio;

import br.pucminas.despacha.spi.Modalidade;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.Set;

/**
 * An option as the core keeps it: already validated (RN12), with the store's rules applied (RN13)
 * and its place in the ordering (RN14, RN15). Different on purpose from the plugin's {@code OpcaoOferecida}.
 */
public record OpcaoFrete(Long id, String pluginId, String transportadora, String servico, Modalidade modalidade,
                         BigDecimal precoOriginal, BigDecimal precoFinal, boolean gratis, int prazoDiasUteis,
                         Set<Destaque> destaques, int posicao) {

    public OpcaoFrete {
        destaques = destaques.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(destaques));
    }

    public static OpcaoFrete oferecida(String pluginId, String transportadora, String servico, Modalidade modalidade,
                                       BigDecimal preco, int prazoDiasUteis) {
        return new OpcaoFrete(null, pluginId, transportadora, servico, modalidade, preco, preco, false,
                prazoDiasUteis, Set.of(), 0);
    }

    public OpcaoFrete gratuita() {
        return new OpcaoFrete(id, pluginId, transportadora, servico, modalidade, precoOriginal,
                BigDecimal.ZERO.setScale(2), true, prazoDiasUteis, destaques, posicao);
    }

    public OpcaoFrete naPosicao(int novaPosicao) {
        return new OpcaoFrete(id, pluginId, transportadora, servico, modalidade, precoOriginal, precoFinal, gratis,
                prazoDiasUteis, destaques, novaPosicao);
    }

    public OpcaoFrete comDestaque(Destaque destaque) {
        Set<Destaque> novos = EnumSet.of(destaque);
        novos.addAll(destaques);
        return new OpcaoFrete(id, pluginId, transportadora, servico, modalidade, precoOriginal, precoFinal, gratis,
                prazoDiasUteis, novos, posicao);
    }
}
