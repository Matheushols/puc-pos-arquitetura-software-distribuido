package br.coop.sol.compensacao.interno;

import br.coop.sol.compensacao.AssinaturaPaga;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Repository
public class RepositorioDeCobrancas {

    private static final int TAMANHO_DO_LOTE = 1000;

    private final JdbcClient jdbc;
    private final JdbcTemplate emLote;

    RepositorioDeCobrancas(JdbcClient jdbc, JdbcTemplate emLote) {
        this.jdbc = jdbc;
        this.emLote = emLote;
    }

    public void incluir(YearMonth mes, List<GatewayDePagamento.Pedido> pedidos,
                        List<GatewayDePagamento.Emitida> emitidas) {
        Map<String, BigDecimal> valores = pedidos.stream().collect(Collectors.toMap(
                GatewayDePagamento.Pedido::numeroUc, GatewayDePagamento.Pedido::valor));
        emLote.batchUpdate("""
                INSERT INTO compensacao.cobranca (numero_uc, mes, valor, status, id_externo, pix)
                VALUES (?, ?, ?, 'EMITIDA', ?, ?)""", emitidas, TAMANHO_DO_LOTE, (comando, emitida) -> {
            comando.setString(1, emitida.numeroUc());
            comando.setString(2, mes.toString());
            comando.setBigDecimal(3, valores.get(emitida.numeroUc()));
            comando.setString(4, emitida.idExterno());
            comando.setString(5, emitida.pix());
        });
    }

    public boolean existe(String idExterno) {
        return jdbc.sql("SELECT count(*) FROM compensacao.cobranca WHERE id_externo = ?").param(idExterno)
                .query(Integer.class).single() > 0;
    }

    /** Empty when it was already paid. */
    public Optional<AssinaturaPaga> pagar(String idExterno, Instant agora) {
        return jdbc.sql("""
                        UPDATE compensacao.cobranca SET status = 'PAGA', paga_em = ?
                        WHERE id_externo = ? AND status = 'EMITIDA' RETURNING numero_uc, mes""")
                .params(Timestamp.from(agora), idExterno)
                .query((linha, numero) -> new AssinaturaPaga(linha.getString("numero_uc"),
                        YearMonth.parse(linha.getString("mes"))))
                .optional();
    }
}
