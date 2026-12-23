package br.coop.sol.assistente.perguntas;

import br.coop.sol.assistente.indexacao.Trecho;

import java.util.Arrays;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** The numbered passages sent to the model, and the check of the numbers it cites back (section 13.3). */
public final class Citacoes {

    private static final Pattern CITACAO = Pattern.compile("\\[(\\d{1,3}(?:\\s*,\\s*\\d{1,3})*)]");

    private Citacoes() {
    }

    public static String numerar(List<Trecho> trechos) {
        return IntStream.range(0, trechos.size()).mapToObj(i -> {
            Trecho trecho = trechos.get(i);
            return "[%d] %s, %s:%n%s".formatted(i + 1, trecho.documento(), trecho.secao(), trecho.texto());
        }).collect(Collectors.joining("\n\n"));
    }

    public static SortedSet<Integer> citadas(String resposta) {
        return CITACAO.matcher(resposta).results()
                .flatMap(citacao -> Arrays.stream(citacao.group(1).split(",")))
                .map(numero -> Integer.valueOf(numero.strip()))
                .collect(Collectors.toCollection(TreeSet::new));
    }

    /** At least one citation, and every one of them pointing to a passage that was really sent. */
    public static boolean validas(String resposta, int enviados) {
        SortedSet<Integer> citadas = citadas(resposta);
        return !citadas.isEmpty() && citadas.first() >= 1 && citadas.last() <= enviados;
    }

    public static List<Fonte> fontes(String resposta, List<Trecho> trechos) {
        return citadas(resposta).stream().map(numero -> Fonte.de(numero, trechos.get(numero - 1))).toList();
    }
}
