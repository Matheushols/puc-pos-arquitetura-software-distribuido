package br.pucminas.pulso.financeiro.persistencia;

import br.pucminas.pulso.financeiro.dominio.InadimplenteFrequente;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

/**
 * Section 15.6: one SQL query over the views of three schemas. The passes come from the view Acesso publishes,
 * never from its table (section 9.3). Parameters are bound, never concatenated (section 17).
 */
@Repository
public class RelatorioRepository {

    private static final String INADIMPLENTES_FREQUENTES = """
            select a.id, a.nome, b.desde, count(p.ocorrida_em) as passagens_liberadas
            from comum.aluno a
            join financeiro.vw_bloqueio b on b.aluno_id = a.id and b.bloqueado
            join acesso.vw_passagens_liberadas p on p.aluno_id = a.id
            where p.ocorrida_em >= b.desde - make_interval(days => ?)
              and (p.ocorrida_em at time zone ?)::date between ? and ?
            group by a.id, a.nome, b.desde
            order by a.nome
            """;

    private final JdbcTemplate jdbc;

    public RelatorioRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<InadimplenteFrequente> inadimplentesFrequentes(int diasTolerancia, String fuso, LocalDate de,
                                                               LocalDate ate) {
        return jdbc.query(INADIMPLENTES_FREQUENTES, (linha, numero) -> new InadimplenteFrequente(linha.getLong("id"),
                        linha.getString("nome"), linha.getTimestamp("desde").toInstant(),
                        linha.getLong("passagens_liberadas")),
                diasTolerancia, fuso, de, ate);
    }
}
