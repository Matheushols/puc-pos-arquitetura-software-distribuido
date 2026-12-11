package br.pucminas.aval.contratos.persistencia;

import br.pucminas.aval.api.simulador.Oferta;
import br.pucminas.aval.api.simulador.Parcela;
import br.pucminas.aval.contratos.dominio.Contrato;
import br.pucminas.aval.contratos.dominio.StatusContrato;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class RepositorioContratos {

    private static final RowMapper<Contrato> CONTRATO = (linha, i) -> new Contrato(
            linha.getObject("id", UUID.class),
            linha.getObject("pedido_id", UUID.class),
            StatusContrato.valueOf(linha.getString("status")),
            linha.getString("envelope_id"),
            linha.getTimestamp("envelope_cancelado_em") != null);

    private final JdbcClient banco;

    public RepositorioContratos(JdbcClient banco) {
        this.banco = banco;
    }

    public Optional<Contrato> doPedidoParaAlterar(UUID pedidoId) {
        return banco.sql("SELECT * FROM contrato WHERE pedido_id = :p FOR UPDATE").param("p", pedidoId)
                .query(CONTRATO).optional();
    }

    public Optional<Contrato> doEnvelopeParaAlterar(String envelopeId) {
        return banco.sql("SELECT * FROM contrato WHERE envelope_id = :e FOR UPDATE").param("e", envelopeId)
                .query(CONTRATO).optional();
    }

    public Contrato doPedido(UUID pedidoId) {
        return banco.sql("SELECT * FROM contrato WHERE pedido_id = :p").param("p", pedidoId).query(CONTRATO).single();
    }

    public Contrato inserir(UUID pedidoId, UUID clienteId, Oferta oferta, Instant agora) {
        banco.sql("""
                        INSERT INTO contrato (id, pedido_id, cliente_id, valor, taxa_mensal, parcelas, valor_parcela, iof,
                            valor_liberado, cet_anual, status, criado_em, atualizado_em)
                        VALUES (:id, :pedido, :cliente, :valor, :taxa, :parcelas, :parcela, :iof, :liberado, :cet,
                            'GERADO', :agora, :agora)
                        ON CONFLICT (pedido_id) DO NOTHING""")
                .param("id", UUID.randomUUID())
                .param("pedido", pedidoId)
                .param("cliente", clienteId)
                .param("valor", oferta.valorSolicitado())
                .param("taxa", oferta.taxaMensal())
                .param("parcelas", oferta.parcelas())
                .param("parcela", oferta.valorParcela())
                .param("iof", oferta.iof())
                .param("liberado", oferta.valorLiberado())
                .param("cet", oferta.cetAnual())
                .param("agora", Timestamp.from(agora))
                .update();
        return doPedido(pedidoId);
    }

    /** A cancellation that arrived before the contract: the late generation finds it and creates nothing. */
    public void inserirCancelado(UUID pedidoId, Instant agora) {
        banco.sql("""
                        INSERT INTO contrato (id, pedido_id, status, criado_em, atualizado_em)
                        VALUES (:id, :pedido, 'CANCELADO', :agora, :agora)
                        ON CONFLICT (pedido_id) DO NOTHING""")
                .param("id", UUID.randomUUID())
                .param("pedido", pedidoId)
                .param("agora", Timestamp.from(agora))
                .update();
    }

    public void mudarStatus(UUID contratoId, StatusContrato status, Instant agora) {
        banco.sql("UPDATE contrato SET status = :status, atualizado_em = :agora WHERE id = :id")
                .param("status", status.name()).param("agora", Timestamp.from(agora)).param("id", contratoId).update();
    }

    public void registrarEnvelope(UUID contratoId, String envelopeId, Instant agora) {
        banco.sql("""
                        UPDATE contrato SET envelope_id = :envelope, status = 'AGUARDANDO_ASSINATURA', atualizado_em = :agora
                        WHERE id = :id""")
                .param("envelope", envelopeId).param("agora", Timestamp.from(agora)).param("id", contratoId).update();
    }

    public void registrarEnvelopeCancelado(UUID contratoId, Instant agora) {
        banco.sql("UPDATE contrato SET envelope_cancelado_em = :agora, atualizado_em = :agora WHERE id = :id")
                .param("agora", Timestamp.from(agora)).param("id", contratoId).update();
    }

    public void ativar(UUID contratoId, LocalDate liberadoEm, List<Parcela> parcelas, Instant agora) {
        for (Parcela parcela : parcelas) {
            banco.sql("""
                            INSERT INTO parcela (id, contrato_id, numero, vencimento, valor, juros, amortizacao, saldo_devedor)
                            VALUES (:id, :contrato, :numero, :vencimento, :valor, :juros, :amortizacao, :saldo)
                            ON CONFLICT (contrato_id, numero) DO NOTHING""")
                    .param("id", UUID.randomUUID())
                    .param("contrato", contratoId)
                    .param("numero", parcela.numero())
                    .param("vencimento", parcela.vencimento())
                    .param("valor", parcela.valor())
                    .param("juros", parcela.juros())
                    .param("amortizacao", parcela.amortizacao())
                    .param("saldo", parcela.saldoDevedor())
                    .update();
        }
        banco.sql("UPDATE contrato SET status = 'ATIVO', liberado_em = :liberado, atualizado_em = :agora WHERE id = :id")
                .param("liberado", liberadoEm).param("agora", Timestamp.from(agora)).param("id", contratoId).update();
    }

    public List<Parcela> parcelasDe(UUID contratoId) {
        return banco.sql("SELECT * FROM parcela WHERE contrato_id = :c ORDER BY numero").param("c", contratoId)
                .query((linha, i) -> new Parcela(linha.getInt("numero"), linha.getObject("vencimento", LocalDate.class),
                        0, linha.getBigDecimal("valor"), linha.getBigDecimal("juros"),
                        linha.getBigDecimal("amortizacao"), linha.getBigDecimal("saldo_devedor")))
                .list();
    }
}
