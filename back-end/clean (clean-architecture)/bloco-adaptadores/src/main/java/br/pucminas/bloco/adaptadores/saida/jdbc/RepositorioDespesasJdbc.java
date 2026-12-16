package br.pucminas.bloco.adaptadores.saida.jdbc;

import br.pucminas.bloco.casosdeuso.portas.RepositorioDespesas;
import br.pucminas.bloco.entidades.Categoria;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.Despesa;
import br.pucminas.bloco.entidades.DespesaId;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

@Repository
public class RepositorioDespesasJdbc implements RepositorioDespesas {

    private final JdbcClient jdbc;

    public RepositorioDespesasJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Despesa> daCompetencia(CondominioId condominio, Competencia competencia) {
        return jdbc.sql("""
                        select * from despesa where condominio_id = :condominio and competencia = :competencia
                        order by categoria, descricao
                        """)
                .param("condominio", condominio.valor())
                .param("competencia", competencia.toString())
                .query(RepositorioDespesasJdbc::despesa).list();
    }

    @Override
    public void salvar(Despesa d) {
        jdbc.sql("""
                        insert into despesa (id, condominio_id, competencia, categoria, descricao, valor)
                        values (:id, :condominio, :competencia, :categoria, :descricao, :valor)
                        """)
                .param("id", d.id().valor())
                .param("condominio", d.condominio().valor())
                .param("competencia", d.competencia().toString())
                .param("categoria", d.categoria().name())
                .param("descricao", d.descricao())
                .param("valor", Colunas.valor(d.valor()))
                .update();
    }

    private static Despesa despesa(ResultSet rs, int linha) throws SQLException {
        return new Despesa(new DespesaId(Colunas.uuid(rs, "id")), new CondominioId(rs.getString("condominio_id")),
                Colunas.competencia(rs, "competencia"), Categoria.valueOf(rs.getString("categoria")),
                rs.getString("descricao"), Colunas.dinheiro(rs, "valor"));
    }
}
