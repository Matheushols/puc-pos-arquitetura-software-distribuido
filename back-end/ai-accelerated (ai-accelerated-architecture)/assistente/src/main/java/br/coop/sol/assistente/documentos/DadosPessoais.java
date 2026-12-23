package br.coop.sol.assistente.documentos;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Section 13.3: CPF, e-mail and phone never enter docs/. Checked by the build and again before indexing. */
public final class DadosPessoais {

    private static final Map<String, Pattern> PADROES = new LinkedHashMap<>();

    static {
        PADROES.put("CPF", Pattern.compile("(?<![\\d.-])\\d{3}\\.?\\d{3}\\.?\\d{3}-?\\d{2}(?![\\d-])"));
        PADROES.put("e-mail", Pattern.compile("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+"));
        PADROES.put("telefone", Pattern.compile("(?<!\\d)(\\+55\\s?)?\\(?\\d{2}\\)?\\s?9?\\d{4}[-\\s]\\d{4}(?!\\d)"));
    }

    private DadosPessoais() {
    }

    /** The kinds found, never the values: they would end up in the log of the build. */
    public static List<String> encontrados(String texto) {
        return PADROES.entrySet().stream().filter(padrao -> padrao.getValue().matcher(texto).find())
                .map(Map.Entry::getKey).toList();
    }
}
