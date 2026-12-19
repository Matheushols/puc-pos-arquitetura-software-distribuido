package br.pucminas.martelo.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.pucminas.martelo.aplicacao.LanceRegistrado;
import br.pucminas.martelo.aplicacao.portas.Lances;
import br.pucminas.martelo.dominio.Comprador;
import br.pucminas.martelo.dominio.Lance;
import br.pucminas.martelo.dominio.MotivoRecusa;
import br.pucminas.martelo.dominio.ResultadoLance;

@Repository
class LanceRepository implements Lances {

    private static final String SELECT = """
            SELECT le.codigo, l.numero, c.nome, c.cidade_uf, la.id_cliente, la.valor_por_cabeca, la.sequencia,
                   la.motivo_recusa, la.seq_conhecida, la.recebido_em, la.instancia
            FROM lance la
            JOIN lote l ON l.id = la.lote_id
            JOIN leilao le ON le.id = l.leilao_id
            JOIN comprador c ON c.id = la.comprador_id
            """;

    private final JdbcClient jdbc;

    LanceRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void incluir(UUID loteId, Lance lance, ResultadoLance resultado) {
        Long sequencia = resultado instanceof ResultadoLance.Aceito aceito ? aceito.evento().sequencia() : null;
        String motivo = resultado instanceof ResultadoLance.Recusado recusado ? recusado.motivo().name() : null;
        jdbc.sql("""
                INSERT INTO lance (id, lote_id, comprador_id, id_cliente, valor_por_cabeca, resultado, motivo_recusa,
                                   sequencia, seq_conhecida, recebido_em, instancia)
                VALUES (:id, :lote, :comprador, :idCliente, :valor, :resultado, :motivo, :sequencia, :conhecida,
                        :recebido, :instancia)
                """)
                .param("id", lance.id()).param("lote", loteId).param("comprador", lance.comprador().compradorId())
                .param("idCliente", lance.idCliente()).param("valor", lance.valorPorCabeca())
                .param("resultado", sequencia == null ? "RECUSADO" : "ACEITO").param("motivo", motivo)
                .param("sequencia", sequencia).param("conhecida", lance.seqConhecida())
                .param("recebido", Colunas.noBanco(lance.recebidoEm())).param("instancia", lance.instancia()).update();
    }

    @Override
    public Optional<LanceRegistrado> jaRegistrado(UUID loteId, UUID compradorId, String idCliente) {
        return jdbc.sql(SELECT + """
                WHERE la.lote_id = :lote AND la.comprador_id = :comprador AND la.id_cliente = :idCliente
                """).param("lote", loteId).param("comprador", compradorId).param("idCliente", idCliente)
                .query(LanceRepository::ler).optional();
    }

    @Override
    public List<LanceRegistrado> doLote(UUID loteId) {
        return jdbc.sql(SELECT + "WHERE la.lote_id = :lote ORDER BY la.recebido_em, la.sequencia NULLS LAST")
                .param("lote", loteId).query(LanceRepository::ler).list();
    }

    private static LanceRegistrado ler(ResultSet linha, int numero) throws SQLException {
        String motivo = linha.getString("motivo_recusa");
        return new LanceRegistrado(linha.getString("codigo"), linha.getInt("numero"),
                Comprador.apelido(linha.getString("nome"), linha.getString("cidade_uf")),
                linha.getString("id_cliente"), linha.getBigDecimal("valor_por_cabeca"),
                linha.getObject("sequencia", Long.class), motivo == null ? null : MotivoRecusa.valueOf(motivo),
                linha.getObject("seq_conhecida", Long.class), Colunas.instante(linha, "recebido_em"),
                linha.getString("instancia"));
    }
}
