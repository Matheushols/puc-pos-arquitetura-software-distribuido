package br.coop.sol.assistente.avaliacao;

import br.coop.sol.assistente.avaliacao.ConjuntoDeAvaliacao.Questao;
import br.coop.sol.assistente.documentos.PastaDeDocumentos;
import br.coop.sol.assistente.perguntas.Fonte;
import br.coop.sol.assistente.perguntas.Perguntas;
import br.coop.sol.assistente.perguntas.Perguntas.Resposta;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

/** Run it at every change of model, of instructions or of how the passages are divided. */
@Service
public class Avaliacao {

    static final String CAMINHO = "docs/avaliacao/perguntas-assistente.yaml";

    private static final YAMLMapper YAML = new YAMLMapper();

    private final PastaDeDocumentos pasta;
    private final Perguntas perguntas;

    Avaliacao(PastaDeDocumentos pasta, Perguntas perguntas) {
        this.pasta = pasta;
        this.perguntas = perguntas;
    }

    public record Item(String id, String pergunta, boolean acertou, String resposta, String esperada,
                       List<String> citados) {
    }

    public record Resultado(int acertos, int total, List<Item> itens) {
    }

    /** With no ids, the whole set. */
    public Resultado avaliar(Set<String> ids) {
        List<Item> itens = conjunto(pasta).perguntas().stream()
                .filter(questao -> ids.isEmpty() || ids.contains(questao.id()))
                .map(this::avaliar).toList();
        return new Resultado((int) itens.stream().filter(Item::acertou).count(), itens.size(), itens);
    }

    private Item avaliar(Questao questao) {
        Resposta resposta = perguntas.responder(questao.pergunta());
        return new Item(questao.id(), questao.pergunta(), questao.acertou(resposta), resposta.resposta(),
                questao.esperada(), resposta.fontes().stream().map(Fonte::arquivo).distinct().toList());
    }

    static ConjuntoDeAvaliacao conjunto(PastaDeDocumentos pasta) {
        try {
            return YAML.readValue(pasta.ler(CAMINHO), ConjuntoDeAvaliacao.class);
        } catch (JsonProcessingException erro) {
            throw new IllegalStateException(CAMINHO + " inválido: " + erro.getOriginalMessage(), erro);
        }
    }
}
