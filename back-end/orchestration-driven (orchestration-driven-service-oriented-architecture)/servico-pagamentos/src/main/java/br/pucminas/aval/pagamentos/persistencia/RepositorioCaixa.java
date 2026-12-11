package br.pucminas.aval.pagamentos.persistencia;

import br.pucminas.aval.api.pagamentos.ResultadoPix;
import br.pucminas.aval.api.pagamentos.StatusPix;
import br.pucminas.aval.pagamentos.dominio.Reserva;
import br.pucminas.aval.pagamentos.dominio.StatusReserva;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
public class RepositorioCaixa {

    private static final RowMapper<Reserva> RESERVA = (linha, i) -> new Reserva(
            linha.getObject("id", UUID.class),
            linha.getObject("pedido_id", UUID.class),
            linha.getBigDecimal("valor"),
            StatusReserva.valueOf(linha.getString("status")));

    private final JdbcClient banco;

    public RepositorioCaixa(JdbcClient banco) {
        this.banco = banco;
    }

    /** Row lock on the request's reservation: reserve, release and deposit of one request never interleave. */
    public Optional<Reserva> reservaDoPedidoParaAlterar(UUID pedidoId) {
        return banco.sql("SELECT * FROM reserva_caixa WHERE pedido_id = :pedido FOR UPDATE")
                .param("pedido", pedidoId).query(RESERVA).optional();
    }

    public Optional<Reserva> reservaDoPedido(UUID pedidoId) {
        return banco.sql("SELECT * FROM reserva_caixa WHERE pedido_id = :pedido")
                .param("pedido", pedidoId).query(RESERVA).optional();
    }

    /** Takes the amount from the cash only if it is there; false otherwise. */
    public boolean debitarCaixa(BigDecimal valor) {
        return banco.sql("UPDATE caixa SET saldo_disponivel = saldo_disponivel - :valor WHERE id = 1 AND saldo_disponivel >= :valor")
                .param("valor", valor).update() == 1;
    }

    public void creditarCaixa(BigDecimal valor) {
        banco.sql("UPDATE caixa SET saldo_disponivel = saldo_disponivel + :valor WHERE id = 1").param("valor", valor).update();
    }

    public BigDecimal saldoDisponivel() {
        return banco.sql("SELECT saldo_disponivel FROM caixa WHERE id = 1").query(BigDecimal.class).single();
    }

    /** Inserts unless the request already has one (the unique key decides between concurrent calls). */
    public Reserva inserirReserva(UUID pedidoId, BigDecimal valor, StatusReserva status, Instant agora) {
        banco.sql("""
                        INSERT INTO reserva_caixa (id, pedido_id, valor, status, criada_em, liberada_em)
                        VALUES (:id, :pedido, :valor, :status, :agora, :liberada)
                        ON CONFLICT (pedido_id) DO NOTHING""")
                .param("id", UUID.randomUUID())
                .param("pedido", pedidoId)
                .param("valor", valor)
                .param("status", status.name())
                .param("agora", Timestamp.from(agora))
                .param("liberada", status == StatusReserva.LIBERADA ? Timestamp.from(agora) : null)
                .update();
        return reservaDoPedido(pedidoId).orElseThrow();
    }

    public void mudarStatus(UUID reservaId, StatusReserva status, Instant agora) {
        banco.sql("""
                        UPDATE reserva_caixa SET status = :status,
                            liberada_em = CASE WHEN :status = 'LIBERADA' THEN :agora ELSE liberada_em END
                        WHERE id = :id""")
                .param("status", status.name())
                .param("agora", Timestamp.from(agora))
                .param("id", reservaId)
                .update();
    }

    public Optional<ResultadoPix> transferenciaComChave(String chaveIdempotencia) {
        return banco.sql("SELECT status, id_fim_a_fim, motivo_falha FROM transferencia_pix WHERE chave_idempotencia = :chave")
                .param("chave", chaveIdempotencia)
                .query((linha, i) -> new ResultadoPix(StatusPix.valueOf(linha.getString("status")),
                        linha.getString("id_fim_a_fim"), linha.getString("motivo_falha")))
                .optional();
    }

    public void registrarTransferencia(UUID reservaId, String chaveCifrada, BigDecimal valor, ResultadoPix resultado,
                                       String chaveIdempotencia, Instant agora) {
        banco.sql("""
                        INSERT INTO transferencia_pix (id, reserva_id, chave_destino_cifrada, valor, status, motivo_falha,
                            id_fim_a_fim, chave_idempotencia, criada_em)
                        VALUES (:id, :reserva, :chave, :valor, :status, :motivo, :e2e, :idempotencia, :agora)""")
                .param("id", UUID.randomUUID())
                .param("reserva", reservaId)
                .param("chave", chaveCifrada)
                .param("valor", valor)
                .param("status", resultado.status().name())
                .param("motivo", resultado.motivo())
                .param("e2e", resultado.idFimAFim())
                .param("idempotencia", chaveIdempotencia)
                .param("agora", Timestamp.from(agora))
                .update();
    }
}
