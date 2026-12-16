package br.pucminas.bloco.adaptadores.saida.jdbc;

import br.pucminas.bloco.casosdeuso.portas.RepositorioCondominios;
import br.pucminas.bloco.entidades.Condominio;
import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.PoliticaEncargos;
import br.pucminas.bloco.entidades.PoliticaFundo;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

@Repository
public class RepositorioCondominiosJdbc implements RepositorioCondominios {

    private final JdbcClient jdbc;

    public RepositorioCondominiosJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Condominio> porId(CondominioId id) {
        return jdbc.sql("select * from condominio where id = :id").param("id", id.valor())
                .query(RepositorioCondominiosJdbc::condominio).optional();
    }

    @Override
    public List<CondominioId> todos() {
        return jdbc.sql("select id from condominio order by id").query(String.class).list().stream()
                .map(CondominioId::new).toList();
    }

    @Override
    public void salvar(Condominio c) {
        jdbc.sql("""
                        insert into condominio (id, nome, cidade, fundo_reserva_pct, dia_vencimento, multa_pct,
                                                juros_mes_pct)
                        values (:id, :nome, :cidade, :fundo, :dia, :multa, :juros)
                        on conflict (id) do update set nome = excluded.nome, cidade = excluded.cidade,
                            fundo_reserva_pct = excluded.fundo_reserva_pct, dia_vencimento = excluded.dia_vencimento,
                            multa_pct = excluded.multa_pct, juros_mes_pct = excluded.juros_mes_pct
                        """)
                .param("id", c.id().valor())
                .param("nome", c.nome())
                .param("cidade", c.cidade())
                .param("fundo", c.politicaFundo().percentual())
                .param("dia", c.diaDeVencimento())
                .param("multa", c.politicaEncargos().multaPercentual())
                .param("juros", c.politicaEncargos().jurosMensalPercentual())
                .update();
    }

    @Override
    public boolean bloquear(CondominioId id) {
        return jdbc.sql("select id from condominio where id = :id for update").param("id", id.valor())
                .query(String.class).optional().isPresent();
    }

    private static Condominio condominio(ResultSet rs, int linha) throws SQLException {
        return new Condominio(new CondominioId(rs.getString("id")), rs.getString("nome"), rs.getString("cidade"),
                new PoliticaFundo(rs.getBigDecimal("fundo_reserva_pct")), rs.getInt("dia_vencimento"),
                new PoliticaEncargos(rs.getBigDecimal("multa_pct"), rs.getBigDecimal("juros_mes_pct")));
    }
}
