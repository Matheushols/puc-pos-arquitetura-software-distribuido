package br.pucminas.plantao.ui.componentes;

import br.pucminas.plantao.apresentacao.observavel.Propriedade;
import br.pucminas.plantao.modelo.entidades.Cor;
import br.pucminas.plantao.ui.vinculo.ComponenteVinculado;
import com.vaadin.flow.component.html.Span;

import java.util.Arrays;
import java.util.Map;

/** The counters at the top of the panel: how many wait, the longest wait, and how many of each colour. */
public final class Cabecalho extends ComponenteVinculado {

    private Cabecalho(Propriedade<Integer> totalAguardando, Propriedade<String> maiorEspera,
                      Propriedade<Map<Cor, Integer>> contagemPorCor) {
        addClassName("cabecalho");
        Span total = new Span();
        Span espera = new Span();
        Span porCor = new Span();
        total.addClassName("contador");
        espera.addClassName("contador");
        porCor.addClassName("contagem-cores");
        add(total, espera, porCor);
        vinculos.texto(totalAguardando, total, n -> "Aguardando: " + n);
        vinculos.texto(maiorEspera, espera, texto -> "Maior espera: " + texto);
        vinculos.ao(contagemPorCor, contagem -> {
            porCor.removeAll();
            Arrays.stream(Cor.values()).filter(contagem::containsKey).forEach(cor -> {
                Span selo = Selos.cor(cor);
                selo.add(new Span(" " + contagem.get(cor)));
                porCor.add(selo);
            });
        });
    }

    public static Cabecalho contadores(Propriedade<Integer> totalAguardando, Propriedade<String> maiorEspera,
                                       Propriedade<Map<Cor, Integer>> contagemPorCor) {
        return new Cabecalho(totalAguardando, maiorEspera, contagemPorCor);
    }
}
