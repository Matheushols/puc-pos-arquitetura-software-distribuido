package br.pucminas.plantao.ui.componentes;

import br.pucminas.plantao.modelo.entidades.Cor;
import br.pucminas.plantao.modelo.dados.Situacao;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;

import java.util.EnumMap;
import java.util.Map;

/**
 * Section 6.2, legibility: a colour is never shown by colour alone. Every badge has the colour, the name in
 * capitals and an icon of its own shape, for people with colour blindness.
 */
public final class Selos {

    private static final Map<Cor, VaadinIcon> ICONES = new EnumMap<>(Map.of(
            Cor.VERMELHO, VaadinIcon.AMBULANCE,
            Cor.LARANJA, VaadinIcon.EXCLAMATION_CIRCLE,
            Cor.AMARELO, VaadinIcon.WARNING,
            Cor.VERDE, VaadinIcon.CIRCLE_THIN,
            Cor.AZUL, VaadinIcon.INFO_CIRCLE));

    private static final Map<Situacao, String> TEXTO_SITUACAO = new EnumMap<>(Map.of(
            Situacao.NO_PRAZO, "no prazo",
            Situacao.ATENCAO, "atenção",
            Situacao.FORA_DO_PRAZO, "fora do prazo"));

    private Selos() {
    }

    public static Span cor(Cor cor) {
        if (cor == null) {
            return new Span();
        }
        Icon icone = ICONES.get(cor).create();
        icone.addClassName("selo-icone");
        Span selo = new Span(icone, new Span(cor.rotulo().toUpperCase()));
        selo.addClassNames("selo", "cor-" + cor.name().toLowerCase());
        selo.getElement().setAttribute("title", cor.prioridade() + ", alvo " + cor.tempoAlvoMin() + " min");
        return selo;
    }

    public static Span espera(String texto, Situacao situacao) {
        Span selo = new Span(texto + " · " + TEXTO_SITUACAO.get(situacao));
        selo.addClassNames("espera", "situacao-" + parte(situacao));
        return selo;
    }

    /** The part name the grid uses to colour the whole line (section 10.1). */
    public static String parte(Situacao situacao) {
        return situacao.name().toLowerCase().replace('_', '-');
    }
}
