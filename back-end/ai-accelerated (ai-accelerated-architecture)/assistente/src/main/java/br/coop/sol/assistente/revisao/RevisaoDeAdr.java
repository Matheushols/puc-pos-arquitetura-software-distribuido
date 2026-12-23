package br.coop.sol.assistente.revisao;

import br.coop.sol.assistente.ModeloDeTexto;
import br.coop.sol.assistente.documentos.Documento;
import br.coop.sol.assistente.documentos.PastaDeDocumentos;
import br.coop.sol.assistente.indexacao.Indice;
import br.coop.sol.assistente.indexacao.Trecho;
import br.coop.sol.assistente.perguntas.Citacoes;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Section 13.4: what needs no AI is done without it, and the review only points things out. People decide. */
@Service
public class RevisaoDeAdr {

    private static final int DECISOES_COMPARADAS = 3;
    private static final int FATOS = 2;
    private static final Pattern CODIGO_DA_ADR = Pattern.compile("ADR-SOL-\\d{2}");
    private static final Map<String, Object> ESQUEMA = Map.of(
            "type", "object",
            "properties", Map.of(
                    "explicacao", Map.of("type", "string"),
                    "contradiz", Map.of("type", "boolean"),
                    "trecho", Map.of("type", "integer")),
            "required", List.of("explicacao", "contradiz", "trecho"));

    private final PastaDeDocumentos pasta;
    private final Indice indice;
    private final ModeloDeTexto modelo;
    private final ObjectMapper json;

    RevisaoDeAdr(PastaDeDocumentos pasta, Indice indice, ModeloDeTexto modelo, ObjectMapper json) {
        this.pasta = pasta;
        this.indice = indice;
        this.modelo = modelo;
        this.json = json;
    }

    public record Resultado(String titulo, Estrutura estrutura, Licencas licencas, Conflito conflito) {
    }

    private record Veredito(String explicacao, boolean contradiz, int trecho) {
    }

    public Resultado revisar(String markdown) {
        Documento adr = Documento.ler("proposta", markdown);
        return new Resultado(adr.titulo(), Estrutura.de(adr), Licencas.de(adr, pasta), compararComAceitas(adr));
    }

    private Conflito compararComAceitas(Documento adr) {
        String codigo = codigo(adr.titulo());
        String busca = adr.titulo().replaceFirst("^ADR-SOL-\\d{2}:?\\s*", "") + "\n" + secao(adr, "Decisão");
        List<Trecho> decisoes = indice.buscar(busca, "docs/adr/", Integer.MAX_VALUE).stream()
                .filter(trecho -> trecho.secao().equals("Decisão"))
                .filter(trecho -> !codigo(trecho.documento()).equals(codigo))
                .limit(DECISOES_COMPARADAS).toList();
        if (decisoes.isEmpty()) {
            return new Conflito(Conflito.Situacao.SEM_CONFLITO, "Ainda não há ADRs aceitas.", null, false, List.of());
        }
        List<Trecho> trechos = Stream.concat(decisoes.stream(),
                indice.buscar(busca, "docs/dominio/regras.md", FATOS).stream()).toList();
        String pedido = "Decisões aceitas (trechos 1 a " + decisoes.size() + ") e fatos (os demais):\n\n"
                + Citacoes.numerar(trechos) + "\n\nADR nova:\n\n" + adr.corpo();
        return conferir(modelo.responderEmJson("conflito", pedido, ESQUEMA), decisoes.size(), trechos, adr);
    }

    /** The answer is discarded unless its citations exist and the contradicted passage is a decision. */
    private Conflito conferir(String resposta, int decisoes, List<Trecho> trechos, Documento adr) {
        Veredito veredito;
        try {
            veredito = json.readValue(resposta, Veredito.class);
        } catch (JsonProcessingException cortada) {
            return Conflito.inconclusivo();
        }
        if (!veredito.contradiz()) {
            return new Conflito(Conflito.Situacao.SEM_CONFLITO, veredito.explicacao(), null, false,
                    Citacoes.validas(veredito.explicacao(), trechos.size())
                            ? Citacoes.fontes(veredito.explicacao(), trechos) : List.of());
        }
        if (veredito.trecho() < 1 || veredito.trecho() > decisoes) {
            return Conflito.inconclusivo();
        }
        String explicacao = Citacoes.validas(veredito.explicacao(), trechos.size())
                ? veredito.explicacao() : veredito.explicacao().replaceAll("\\s*\\[[\\d, ]+]", "")
                + " [" + veredito.trecho() + "]";
        String contrariada = codigo(trechos.get(veredito.trecho() - 1).documento());
        return new Conflito(Conflito.Situacao.CONTRADIZ, explicacao, contrariada, adr.corpo().contains(contrariada),
                Citacoes.fontes(explicacao + "[" + veredito.trecho() + "]", trechos));
    }

    private static String secao(Documento adr, String nome) {
        Matcher secao = Pattern.compile("(?ms)^#{2,3} " + nome + "\\s*$(.*?)(?=^#{2,3} |\\z)").matcher(adr.corpo());
        return secao.find() ? secao.group(1).strip() : "";
    }

    private static String codigo(String titulo) {
        Matcher codigo = CODIGO_DA_ADR.matcher(titulo);
        return codigo.find() ? codigo.group() : titulo;
    }
}
