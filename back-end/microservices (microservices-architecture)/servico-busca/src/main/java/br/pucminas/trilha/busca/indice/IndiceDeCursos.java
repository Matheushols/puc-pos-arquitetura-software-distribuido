package br.pucminas.trilha.busca.indice;

import br.pucminas.trilha.busca.dominio.Consulta;
import br.pucminas.trilha.busca.dominio.CursoEncontrado;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.http.HttpClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The read model of section 9.2, over the OpenSearch REST API. Updates are partial and versioned: a late event of an
 * older version of the course never overwrites a newer one, and the grade may arrive before the course.
 */
@Component
public class IndiceDeCursos {

    private static final Logger LOG = LoggerFactory.getLogger(IndiceDeCursos.class);
    /** Applies the course fields only when the event is not older than what the index has. */
    private static final String SE_MAIS_NOVO = """
            if (ctx._source.versao == null || ctx._source.versao <= params.doc.versao) {
              ctx._source.putAll(params.doc);
            } else {
              ctx.op = 'none';
            }""";

    private final RestClient http;
    private final String indice;
    private final ObjectMapper json;
    private volatile boolean preparado;

    public IndiceDeCursos(OpenSearchProperties propriedades, ObjectMapper json) {
        HttpClient cliente = HttpClient.newBuilder().connectTimeout(propriedades.tempoLimite()).build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(cliente);
        fabrica.setReadTimeout(propriedades.tempoLimite());
        this.http = RestClient.builder().baseUrl(propriedades.url()).requestFactory(fabrica).build();
        this.indice = propriedades.indice();
        this.json = json;
    }

    /** Creates the index with its mapping before the first write, so no field gets a dynamic mapping. */
    public void preparar() {
        if (preparado) {
            return;
        }
        Map<String, Object> mapeamento = Map.of("mappings", Map.of("properties", Map.ofEntries(
                Map.entry("titulo", Map.of("type", "text")),
                Map.entry("descricao", Map.of("type", "text")),
                Map.entry("categoria", Map.of("type", "keyword")),
                Map.entry("nivel", Map.of("type", "keyword")),
                Map.entry("precoAvulso", Map.of("type", "scaled_float", "scaling_factor", 100)),
                Map.entry("duracaoHoras", Map.of("type", "integer")),
                Map.entry("nota", Map.of("type", "float")),
                Map.entry("totalAvaliacoes", Map.of("type", "integer")),
                Map.entry("versao", Map.of("type", "integer")),
                Map.entry("publicado", Map.of("type", "boolean")))));
        http.put().uri("/{indice}", indice).contentType(MediaType.APPLICATION_JSON).body(mapeamento).retrieve()
                .onStatus(status -> status.value() == 400, (pedido, resposta) ->
                        LOG.debug("Índice {} já existe.", indice))
                .toBodilessEntity();
        preparado = true;
    }

    public void publicarCurso(String cursoId, int versao, String titulo, String descricao, String categoria,
                              String nivel, BigDecimal preco, int duracaoTotalSegundos) {
        ObjectNode doc = json.createObjectNode()
                .put("versao", versao).put("titulo", titulo).put("descricao", descricao)
                .put("categoria", categoria).put("nivel", nivel).put("precoAvulso", preco)
                .put("duracaoHoras", (int) Math.ceil(duracaoTotalSegundos / 3600.0)).put("publicado", true);
        atualizarComScript(cursoId, doc);
    }

    public void despublicarCurso(String cursoId, int versao) {
        atualizarComScript(cursoId, json.createObjectNode().put("versao", versao).put("publicado", false));
    }

    public void atualizarNota(String cursoId, BigDecimal nota, int total) {
        ObjectNode doc = json.createObjectNode().put("totalAvaliacoes", total);
        if (nota == null) {
            doc.putNull("nota");
        } else {
            doc.put("nota", nota);
        }
        ObjectNode corpo = json.createObjectNode();
        corpo.set("doc", doc);
        corpo.put("doc_as_upsert", true);
        atualizar(cursoId, corpo);
    }

    public List<CursoEncontrado> buscar(Consulta consulta) {
        JsonNode resposta = http.post().uri("/{indice}/_search", indice).contentType(MediaType.APPLICATION_JSON)
                .body(pesquisa(consulta)).retrieve().body(JsonNode.class);
        List<CursoEncontrado> cursos = new ArrayList<>();
        for (JsonNode acerto : resposta.path("hits").path("hits")) {
            JsonNode d = acerto.path("_source");
            BigDecimal nota = d.path("nota").isNumber()
                    ? d.path("nota").decimalValue().setScale(1, RoundingMode.HALF_UP) : null;
            cursos.add(new CursoEncontrado(acerto.path("_id").asText(), d.path("titulo").asText(),
                    d.path("descricao").asText(null), d.path("categoria").asText(), d.path("nivel").asText(),
                    d.path("precoAvulso").decimalValue(), d.path("duracaoHoras").asInt(), nota,
                    d.path("totalAvaliacoes").asInt(), nota == null));
        }
        return cursos;
    }

    private ObjectNode pesquisa(Consulta consulta) {
        ObjectNode corpo = json.createObjectNode().put("size", consulta.tamanho());
        ObjectNode bool = corpo.putObject("query").putObject("bool");
        ArrayNode filtros = bool.putArray("filter");
        filtros.addObject().putObject("term").put("publicado", true);
        if (consulta.categoria() != null) {
            filtros.addObject().putObject("term").put("categoria", consulta.categoria());
        }
        if (consulta.nivel() != null) {
            filtros.addObject().putObject("term").put("nivel", consulta.nivel());
        }
        if (consulta.texto() != null) {
            ObjectNode multi = bool.putArray("must").addObject().putObject("multi_match");
            multi.put("query", consulta.texto()).put("fuzziness", "AUTO");
            multi.putArray("fields").add("titulo^3").add("descricao");
        }
        ArrayNode ordem = corpo.putArray("sort");
        switch (consulta.ordem()) {
            case NOTA -> ordem.addObject().putObject("nota").put("order", "desc").put("missing", "_last");
            case PRECO -> ordem.addObject().putObject("precoAvulso").put("order", "asc");
            case RECENTES -> ordem.addObject().putObject("versao").put("order", "desc");
            case RELEVANCIA -> ordem.add("_score");
        }
        return corpo;
    }

    private void atualizarComScript(String cursoId, ObjectNode doc) {
        ObjectNode corpo = json.createObjectNode();
        ObjectNode script = corpo.putObject("script");
        script.put("source", SE_MAIS_NOVO).put("lang", "painless");
        script.putObject("params").set("doc", doc);
        corpo.set("upsert", doc);
        atualizar(cursoId, corpo);
    }

    private void atualizar(String cursoId, ObjectNode corpo) {
        preparar();
        http.post().uri("/{indice}/_update/{id}?retry_on_conflict=3", indice, cursoId)
                .contentType(MediaType.APPLICATION_JSON).body(corpo).retrieve()
                .onStatus(HttpStatusCode::isError, (pedido, resposta) -> {
                    throw new IllegalStateException("OpenSearch recusou a atualização de " + cursoId + ": "
                            + resposta.getStatusCode());
                })
                .toBodilessEntity();
    }
}
