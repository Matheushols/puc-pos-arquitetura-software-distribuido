package br.pucminas.garagem.interacoes.persistencia;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.pucminas.garagem.interacoes.dominio.AlertaDePreco;
import br.pucminas.garagem.interacoes.dominio.Alertas;

@Repository
class AlertaRepository implements Alertas {

    private static final String COLUNAS = "id, comprador_id, anuncio_id, preco_anterior, preco_novo, alterado_em";

    private final JdbcClient jdbc;

    AlertaRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<AlertaDePreco> criar(UUID anuncioId, BigDecimal precoAnterior, BigDecimal precoNovo, Instant quando) {
        return jdbc.sql("""
                INSERT INTO alerta_preco (comprador_id, anuncio_id, preco_anterior, preco_novo, alterado_em)
                SELECT comprador_id, anuncio_id, :anterior, :novo, :quando FROM favorito WHERE anuncio_id = :anuncio
                RETURNING %s
                """.formatted(COLUNAS))
                .param("anterior", precoAnterior).param("novo", precoNovo).param("quando", Colunas.noBanco(quando))
                .param("anuncio", anuncioId).query(AlertaRepository::ler).list();
    }

    @Override
    public List<AlertaDePreco> pendentes(UUID compradorId) {
        return jdbc.sql("SELECT " + COLUNAS + " FROM alerta_preco "
                + "WHERE comprador_id = :comprador AND entregue_em IS NULL ORDER BY id LIMIT 100")
                .param("comprador", compradorId).query(AlertaRepository::ler).list();
    }

    @Override
    public void marcarEntregues(Collection<Long> ids, Instant quando) {
        jdbc.sql("UPDATE alerta_preco SET entregue_em = :quando WHERE id IN (:ids) AND entregue_em IS NULL")
                .param("quando", Colunas.noBanco(quando)).param("ids", ids).update();
    }

    private static AlertaDePreco ler(ResultSet linha, int numero) throws SQLException {
        return new AlertaDePreco(linha.getLong("id"), Colunas.uuid(linha, "comprador_id"),
                Colunas.uuid(linha, "anuncio_id"), linha.getBigDecimal("preco_anterior"),
                linha.getBigDecimal("preco_novo"), Colunas.instante(linha, "alterado_em"));
    }
}
