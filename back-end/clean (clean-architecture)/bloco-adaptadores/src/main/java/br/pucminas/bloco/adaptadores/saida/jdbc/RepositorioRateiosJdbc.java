package br.pucminas.bloco.adaptadores.saida.jdbc;

import br.pucminas.bloco.casosdeuso.portas.RepositorioRateios;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.Cota;
import br.pucminas.bloco.entidades.Rateio;
import br.pucminas.bloco.entidades.UnidadeId;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** A closed month and its quotas, stored as they were calculated (section 10.2). */
@Repository
public class RepositorioRateiosJdbc implements RepositorioRateios {

    private final JdbcClient jdbc;

    public RepositorioRateiosJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean existe(CondominioId condominio, Competencia competencia) {
        return jdbc.sql("select count(*) from rateio where condominio_id = :condominio and competencia = :competencia")
                .param("condominio", condominio.valor()).param("competencia", competencia.toString())
                .query(Integer.class).single() > 0;
    }

    @Override
    public Optional<Rateio> buscar(CondominioId condominio, Competencia competencia) {
        List<Cota> cotas = jdbc.sql("""
                        select unidade_id, valor from cota
                        where condominio_id = :condominio and competencia = :competencia
                        """)
                .param("condominio", condominio.valor()).param("competencia", competencia.toString())
                .query((rs, linha) -> new Cota(new UnidadeId(Colunas.uuid(rs, "unidade_id")),
                        Colunas.dinheiro(rs, "valor")))
                .list();
        return jdbc.sql("select * from rateio where condominio_id = :condominio and competencia = :competencia")
                .param("condominio", condominio.valor()).param("competencia", competencia.toString())
                .query((rs, linha) -> Rateio.reconstituir(competencia, Colunas.dinheiro(rs, "despesas_ordinarias"),
                        Colunas.dinheiro(rs, "fundo_reserva"), Colunas.dinheiro(rs, "sobra_fundo"), cotas))
                .optional();
    }

    @Override
    public void salvar(CondominioId condominio, Rateio rateio, Instant fechadoEm) {
        jdbc.sql("""
                        insert into rateio (condominio_id, competencia, despesas_ordinarias, fundo_reserva,
                                            sobra_fundo, fechado_em)
                        values (:condominio, :competencia, :ordinarias, :fundo, :sobra, :fechadoEm)
                        """)
                .param("condominio", condominio.valor())
                .param("competencia", rateio.competencia().toString())
                .param("ordinarias", Colunas.valor(rateio.despesasOrdinarias()))
                .param("fundo", Colunas.valor(rateio.fundoReserva()))
                .param("sobra", Colunas.valor(rateio.sobraParaFundo()))
                .param("fechadoEm", Colunas.timestamp(fechadoEm))
                .update();
        rateio.cotas().forEach(cota -> jdbc.sql("""
                        insert into cota (condominio_id, competencia, unidade_id, valor)
                        values (:condominio, :competencia, :unidade, :valor)
                        """)
                .param("condominio", condominio.valor())
                .param("competencia", rateio.competencia().toString())
                .param("unidade", cota.unidade().valor())
                .param("valor", Colunas.valor(cota.valor()))
                .update());
    }

    @Override
    public boolean cobrado(CondominioId condominio, Competencia competencia) {
        return jdbc.sql("""
                        select count(*) from rateio
                        where condominio_id = :condominio and competencia = :competencia and cobrado_em is not null
                        """)
                .param("condominio", condominio.valor()).param("competencia", competencia.toString())
                .query(Integer.class).single() > 0;
    }

    @Override
    public void marcarCobrado(CondominioId condominio, Competencia competencia, Instant cobradoEm) {
        jdbc.sql("update rateio set cobrado_em = :em where condominio_id = :condominio and competencia = :competencia")
                .param("em", Colunas.timestamp(cobradoEm))
                .param("condominio", condominio.valor())
                .param("competencia", competencia.toString())
                .update();
    }
}
