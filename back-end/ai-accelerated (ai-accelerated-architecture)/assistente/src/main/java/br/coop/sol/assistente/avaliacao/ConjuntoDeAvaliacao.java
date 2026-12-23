package br.coop.sol.assistente.avaliacao;

import br.coop.sol.assistente.perguntas.Fonte;
import br.coop.sol.assistente.perguntas.Perguntas.Resposta;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.text.Normalizer;
import java.util.List;
import java.util.regex.Pattern;

/** docs/avaliacao/perguntas-assistente.yaml: questions with a known answer (section 21.2). */
record ConjuntoDeAvaliacao(List<Questao> perguntas) {

    /**
     * Correct means that one of the documents is cited and that every expected fact is in the answer. A fact is a
     * regular expression, without accents. A question without documents must get "not found".
     */
    record Questao(String id, String pergunta, String esperada, List<String> documentos,
                   @JsonProperty("deve-conter") List<String> deveConter) {

        boolean acertou(Resposta resposta) {
            if (documentos == null || documentos.isEmpty()) {
                return !resposta.encontrada();
            }
            return resposta.encontrada()
                    && resposta.fontes().stream().map(Fonte::arquivo).anyMatch(documentos::contains)
                    && deveConter.stream().allMatch(fato -> contem(resposta.resposta(), fato));
        }

        private static boolean contem(String resposta, String fato) {
            String semAcentos = Normalizer.normalize(resposta, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
            return Pattern.compile(fato, Pattern.CASE_INSENSITIVE).matcher(semAcentos).find();
        }
    }
}
