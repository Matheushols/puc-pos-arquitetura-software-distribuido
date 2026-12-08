package br.pucminas.pulso.acesso.persistencia;

import br.pucminas.pulso.acesso.dominio.SituacaoAcesso;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Reads acesso.vw_situacao_acesso, the join of the enrollment and block views, plain SQL on the hot path
 * of the turnstile (p95 under 200 ms, section 6.1). Also reads the unit's time zone from the common schema.
 */
@Repository
public class SituacaoAcessoRepository {

    private static final String COLUNAS = """
            select aluno_id, primeiro_nome, codigo_carteirinha, status_matricula, faixa_horario, unidades_permitidas,
                   bloqueado_financeiro, em_dia
            from acesso.vw_situacao_acesso
            """;

    private static final RowMapper<SituacaoAcesso> SITUACAO = SituacaoAcessoRepository::situacao;

    private final JdbcTemplate jdbc;

    public SituacaoAcessoRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<SituacaoAcesso> porCarteirinha(String carteirinha) {
        return jdbc.query(COLUNAS + " where codigo_carteirinha = ?", SITUACAO, carteirinha).stream().findFirst();
    }

    /** RN14: students that the turnstile of this unit may let in while offline. */
    public List<SituacaoAcesso> liberadosNaUnidade(Long unidadeId) {
        return jdbc.query(COLUNAS + """
                 where status_matricula = 'ATIVA' and ? = any(unidades_permitidas) and not bloqueado_financeiro
                 order by aluno_id
                """, SITUACAO, unidadeId);
    }

    public ZoneId fusoDaUnidade(Long unidadeId) {
        return ZoneId.of(jdbc.queryForObject("select fuso_horario from comum.unidade where id = ?", String.class,
                unidadeId));
    }

    private static SituacaoAcesso situacao(ResultSet linha, int numero) throws SQLException {
        return new SituacaoAcesso(linha.getLong("aluno_id"), linha.getString("primeiro_nome"),
                linha.getString("codigo_carteirinha"), linha.getString("status_matricula"),
                linha.getString("faixa_horario"), unidades(linha.getArray("unidades_permitidas")),
                linha.getBoolean("bloqueado_financeiro"), linha.getBoolean("em_dia"));
    }

    private static List<Long> unidades(Array array) throws SQLException {
        return array == null ? List.of() : Arrays.asList((Long[]) array.getArray());
    }
}
