package br.pucminas.largada.resultados.aplicacao;

import br.pucminas.largada.cronometragem.regras.StatusResultado;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * RN06: the overall ranking by gross time and the one of each category by net time. While the result is live the
 * positions are computed when read; at the official result they are frozen in the table.
 */
@Repository
public class Classificacao {

    private static final String POSICOES = """
            SELECT r.*, p.numero_peito, p.categoria, p.nome_cifrado, p.nome_publico,
                   CASE WHEN r.status IN ('EXTRAOFICIAL', 'OFICIAL') THEN
                        rank() OVER (PARTITION BY r.status IN ('EXTRAOFICIAL', 'OFICIAL') ORDER BY r.tempo_bruto_ms) END AS geral,
                   CASE WHEN r.status IN ('EXTRAOFICIAL', 'OFICIAL') THEN
                        rank() OVER (PARTITION BY p.categoria, r.status IN ('EXTRAOFICIAL', 'OFICIAL') ORDER BY r.tempo_liquido_ms) END AS na_categoria
              FROM resultado r JOIN participante p ON p.inscricao_id = r.inscricao_id
             WHERE r.prova_id = ?""";

    private final JdbcTemplate jdbc;

    Classificacao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Linha(UUID inscricaoId, int numeroPeito, String categoria, String nomeCifrado, boolean nomePublico,
                        Integer brutoMs, Integer liquidoMs, StatusResultado status, String motivo, Integer posicaoGeral,
                        Integer posicaoCategoria) {
    }

    /** @param categoria null for the overall ranking */
    public List<Linha> pagina(UUID provaId, boolean oficial, String categoria, int pagina, int tamanho) {
        String ordem = categoria == null ? "geral" : "na_categoria";
        return jdbc.query("SELECT * FROM (" + consulta(oficial) + ") c WHERE (?::varchar IS NULL OR categoria = ?)"
                        + " AND status IN ('EXTRAOFICIAL', 'OFICIAL') ORDER BY " + ordem + ", numero_peito LIMIT ? OFFSET ?",
                (l, n) -> linha(l), provaId, categoria, categoria, tamanho, pagina * tamanho);
    }

    public Optional<Linha> doCorredor(UUID provaId, boolean oficial, UUID inscricaoId) {
        return jdbc.query("SELECT * FROM (" + consulta(oficial) + ") c WHERE inscricao_id = ?", (l, n) -> linha(l),
                provaId, inscricaoId).stream().findFirst();
    }

    public List<Linha> aVerificar(UUID provaId) {
        return jdbc.query("SELECT * FROM (" + consulta(false) + ") c WHERE status = 'VERIFICAR' ORDER BY numero_peito",
                (l, n) -> linha(l), provaId);
    }

    /** The official positions are those at the moment of the official result, and they never change after it. */
    public void congelar(UUID provaId) {
        jdbc.update("""
                UPDATE resultado r SET status = 'OFICIAL', posicao_geral = c.geral, posicao_categoria = c.na_categoria
                  FROM (%s) c WHERE r.inscricao_id = c.inscricao_id AND c.status = 'EXTRAOFICIAL'""".formatted(POSICOES), provaId);
    }

    private static String consulta(boolean oficial) {
        if (!oficial) {
            return POSICOES;
        }
        return """
                SELECT r.*, p.numero_peito, p.categoria, p.nome_cifrado, p.nome_publico,
                       r.posicao_geral AS geral, r.posicao_categoria AS na_categoria
                  FROM resultado r JOIN participante p ON p.inscricao_id = r.inscricao_id
                 WHERE r.prova_id = ?""";
    }

    private static Linha linha(java.sql.ResultSet l) throws java.sql.SQLException {
        return new Linha(l.getObject("inscricao_id", UUID.class), l.getInt("numero_peito"), l.getString("categoria"),
                l.getString("nome_cifrado"), l.getBoolean("nome_publico"), inteiro(l, "tempo_bruto_ms"),
                inteiro(l, "tempo_liquido_ms"), StatusResultado.valueOf(l.getString("status")),
                l.getString("motivo"), inteiro(l, "geral"), inteiro(l, "na_categoria"));
    }

    /** rank() is a bigint, the stored positions are int: both fit an Integer. */
    private static Integer inteiro(java.sql.ResultSet l, String coluna) throws java.sql.SQLException {
        Object valor = l.getObject(coluna);
        return valor == null ? null : ((Number) valor).intValue();
    }
}
