package br.pucminas.garagem.plataforma.sql;

import java.util.List;

import javax.sql.DataSource;

import net.ttddyy.dsproxy.ExecutionInfo;
import net.ttddyy.dsproxy.QueryInfo;
import net.ttddyy.dsproxy.listener.QueryExecutionListener;
import net.ttddyy.dsproxy.support.ProxyDataSource;
import net.ttddyy.dsproxy.support.ProxyDataSourceBuilder;

/** Counts every statement sent to the database. A JDBC batch is a single round trip and counts once. */
public final class FonteDeDadosContada {

    private FonteDeDadosContada() {
    }

    public static DataSource envolver(DataSource fonte) {
        if (fonte instanceof ProxyDataSource) {
            return fonte;
        }
        return ProxyDataSourceBuilder.create(fonte).name("garagem").listener(new Ouvinte()).build();
    }

    private static final class Ouvinte implements QueryExecutionListener {

        @Override
        public void beforeQuery(ExecutionInfo execucao, List<QueryInfo> consultas) {
            // only finished statements matter
        }

        @Override
        public void afterQuery(ExecutionInfo execucao, List<QueryInfo> consultas) {
            ContadorSql.somar();
        }
    }
}
