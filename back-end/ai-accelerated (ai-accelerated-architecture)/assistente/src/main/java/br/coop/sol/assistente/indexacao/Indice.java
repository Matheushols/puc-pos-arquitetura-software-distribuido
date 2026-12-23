package br.coop.sol.assistente.indexacao;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** The passages in pgvector, found by meaning and by words at the same time. */
@Repository
public class Indice {

    /** The embedding model was trained with these prefixes, one for each side of the search. */
    private static final String PREFIXO_DO_TRECHO = "search_document: ";
    private static final String PREFIXO_DA_PERGUNTA = "search_query: ";

    private static final Pattern CODIGO = Pattern.compile("(?i)\\b(RN|RF|UC)\\d{2}\\b|\\bADR-SOL-\\d{2}\\b");

    private final JdbcClient jdbc;
    private final EmbeddingModel embeddings;

    Indice(JdbcClient jdbc, EmbeddingModel embeddings) {
        this.jdbc = jdbc;
        this.embeddings = embeddings;
    }

    public Map<String, String> resumos() {
        return jdbc.sql("SELECT caminho, resumo FROM documento").query((linha, numero) ->
                        Map.entry(linha.getString("caminho"), linha.getString("resumo")))
                .list().stream().collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    @Transactional
    public void substituir(String caminho, String resumo, List<Trecho> trechos) {
        remover(caminho);
        List<float[]> vetores = embeddings.embed(
                trechos.stream().map(trecho -> PREFIXO_DO_TRECHO + trecho.comContexto()).toList());
        jdbc.sql("INSERT INTO documento (caminho, resumo) VALUES (?, ?)").params(caminho, resumo).update();
        for (int i = 0; i < trechos.size(); i++) {
            Trecho trecho = trechos.get(i);
            jdbc.sql("""
                            INSERT INTO trecho (caminho, documento, secao, texto, vetor)
                            VALUES (?, ?, ?, ?, ?::vector)""")
                    .params(caminho, trecho.documento(), trecho.secao(), trecho.texto(),
                            Arrays.toString(vetores.get(i)))
                    .update();
        }
    }

    public void remover(String caminho) {
        jdbc.sql("DELETE FROM documento WHERE caminho = ?").param(caminho).update();
    }

    /**
     * Reciprocal rank fusion of the two searches. The meaning finds other words for the same thing, and the words
     * find names and numbers. A code in the question, such as RN06, puts the passages that define it first.
     */
    public List<Trecho> buscar(String pergunta, String prefixoDoCaminho, int quantidade) {
        String codigos = CODIGO.matcher(pergunta).results().map(MatchResult::group)
                .map(String::toUpperCase).distinct().collect(Collectors.joining("|"));
        return jdbc.sql("""
                        WITH candidato AS (SELECT * FROM trecho WHERE starts_with(caminho, :prefixo)),
                             pergunta AS (SELECT replace(plainto_tsquery('portuguese', :pergunta)::text, '&', '|')::tsquery
                                                     AS palavras),
                             por_sentido AS (SELECT id, row_number() OVER (ORDER BY vetor <=> :vetor::vector) AS posicao
                                             FROM candidato),
                             por_palavra AS (SELECT id, row_number() OVER (ORDER BY ts_rank_cd(busca, palavras, 1) DESC)
                                                        AS posicao
                                             FROM candidato, pergunta WHERE busca @@ palavras)
                        SELECT c.caminho, c.documento, c.secao, c.texto
                        FROM candidato c
                                 JOIN por_sentido s ON s.id = c.id
                                 LEFT JOIN por_palavra p ON p.id = c.id
                        ORDER BY CASE WHEN :codigos <> '' AND (c.documento || ' ' || c.secao) ~ :codigos THEN 1 ELSE 0 END
                                     DESC,
                                 1.0 / (60 + s.posicao) + coalesce(1.0 / (60 + p.posicao), 0) DESC, c.id
                        LIMIT :quantidade""")
                .param("prefixo", prefixoDoCaminho)
                .param("pergunta", pergunta)
                .param("vetor", Arrays.toString(embeddings.embed(PREFIXO_DA_PERGUNTA + pergunta)))
                .param("codigos", codigos)
                .param("quantidade", quantidade)
                .query(Trecho.class).list();
    }
}
