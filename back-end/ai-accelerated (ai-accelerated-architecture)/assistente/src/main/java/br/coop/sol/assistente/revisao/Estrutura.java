package br.coop.sol.assistente.revisao;

import br.coop.sol.assistente.documentos.Documento;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** First check of section 13.4, without AI: the mandatory sections, with something written in them. */
public record Estrutura(boolean completa, List<String> faltando) {

    private static final List<String> SECOES = List.of("Contexto", "Alternativas", "Decisão", "Consequências");

    static Estrutura de(Documento adr) {
        List<String> faltando = new ArrayList<>(SECOES.stream().filter(secao -> !tem(adr, secao)).toList());
        if (adr.rotulo().isEmpty()) {
            faltando.add("origem");
        }
        if (!adr.informa("revisado-por")) {
            faltando.add("revisado-por");
        }
        return new Estrutura(faltando.isEmpty(), List.copyOf(faltando));
    }

    private static boolean tem(Documento adr, String secao) {
        return Pattern.compile("(?m)^#{2,3} " + secao + "\\s*\\n(?:\\s*\\n)*(?!#)\\S").matcher(adr.corpo()).find();
    }
}
