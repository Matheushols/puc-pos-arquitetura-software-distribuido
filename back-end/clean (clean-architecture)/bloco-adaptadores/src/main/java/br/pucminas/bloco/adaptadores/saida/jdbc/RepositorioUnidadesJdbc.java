package br.pucminas.bloco.adaptadores.saida.jdbc;

import br.pucminas.bloco.casosdeuso.portas.RepositorioUnidades;
import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.FracaoIdeal;
import br.pucminas.bloco.entidades.Unidade;
import br.pucminas.bloco.entidades.UnidadeId;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

@Repository
public class RepositorioUnidadesJdbc implements RepositorioUnidades {

    private final JdbcClient jdbc;

    public RepositorioUnidadesJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Unidade> doCondominio(CondominioId condominio) {
        return jdbc.sql("""
                        select * from unidade where condominio_id = :condominio
                        order by length(identificacao), identificacao
                        """)
                .param("condominio", condominio.valor()).query(RepositorioUnidadesJdbc::unidade).list();
    }

    @Override
    public Optional<Unidade> porId(UnidadeId id) {
        return jdbc.sql("select * from unidade where id = :id").param("id", id.valor())
                .query(RepositorioUnidadesJdbc::unidade).optional();
    }

    @Override
    public void salvarTodas(List<Unidade> unidades) {
        unidades.forEach(u -> jdbc.sql("""
                        insert into unidade (id, condominio_id, identificacao, fracao_num, fracao_den)
                        values (:id, :condominio, :identificacao, :num, :den)
                        """)
                .param("id", u.id().valor())
                .param("condominio", u.condominio().valor())
                .param("identificacao", u.identificacao())
                .param("num", u.fracao().numerador())
                .param("den", u.fracao().denominador())
                .update());
    }

    private static Unidade unidade(ResultSet rs, int linha) throws SQLException {
        return new Unidade(new UnidadeId(Colunas.uuid(rs, "id")), new CondominioId(rs.getString("condominio_id")),
                rs.getString("identificacao"), new FracaoIdeal(rs.getLong("fracao_num"), rs.getLong("fracao_den")));
    }
}
