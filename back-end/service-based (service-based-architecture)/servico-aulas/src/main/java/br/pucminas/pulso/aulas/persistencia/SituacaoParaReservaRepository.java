package br.pucminas.pulso.aulas.persistencia;

import br.pucminas.pulso.aulas.dominio.SituacaoParaReserva;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.ZoneId;
import java.util.Optional;

/**
 * Reads the views Matriculas and Financeiro publish (section 8.3), and the units of the common schema.
 * Never their tables: svc_aulas has no permission for that.
 */
@Repository
public class SituacaoParaReservaRepository {

    private final JdbcTemplate jdbc;

    public SituacaoParaReservaRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<SituacaoParaReserva> doAluno(Long alunoId) {
        return jdbc.query("""
                        select m.status, m.abrangencia, m.faixa_horario, m.unidade_base_id, coalesce(b.bloqueado, false) as bloqueado
                        from matriculas.vw_matricula_vigente m
                        left join financeiro.vw_bloqueio b on b.aluno_id = m.aluno_id
                        where m.aluno_id = ?
                        """,
                (linha, numero) -> new SituacaoParaReserva(linha.getString("status"), linha.getString("abrangencia"),
                        linha.getString("faixa_horario"), linha.getLong("unidade_base_id"), linha.getBoolean("bloqueado")),
                alunoId).stream().findFirst();
    }

    public Optional<ZoneId> fusoDaUnidade(Long unidadeId) {
        return jdbc.queryForList("select fuso_horario from comum.unidade where id = ?", String.class, unidadeId)
                .stream().findFirst().map(ZoneId::of);
    }
}
