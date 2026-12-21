package br.pucminas.largada.pagamentos;

import br.pucminas.largada.pagamentos.dados.Pagamento;
import br.pucminas.largada.pagamentos.dados.RepositorioDePagamentos;
import br.pucminas.largada.pagamentos.gateway.GatewayDePagamento;
import br.pucminas.largada.plataforma.eventos.Eventos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/**
 * RF03. The confirmation is published only after the payment is saved, and the request fails when it does not reach
 * JetStream: the gateway then sends the notification again, and the publication is repeated with the same id.
 */
@Service
public class Cobrancas {

    private static final Logger LOG = LoggerFactory.getLogger(Cobrancas.class);

    private final RepositorioDePagamentos pagamentos;
    private final GatewayDePagamento gateway;
    private final Eventos eventos;

    Cobrancas(RepositorioDePagamentos pagamentos, GatewayDePagamento gateway, Eventos eventos) {
        this.pagamentos = pagamentos;
        this.gateway = gateway;
        this.eventos = eventos;
    }

    /**
     * The same entry always gets the same charge, so a retry of the mesh or of Inscrições is harmless. A pending
     * charge asks the gateway again with the same key: a card paid while the confirmation failed is confirmed now.
     */
    public Pagamento cobrar(UUID inscricaoId, BigDecimal valor, String meio) {
        Pagamento existente = pagamentos.daInscricao(inscricaoId).orElse(null);
        if (existente != null && existente.status() != Pagamento.Status.PENDENTE) {
            return existente;
        }
        GatewayDePagamento.Cobranca cobranca = gateway.cobrar(inscricaoId, valor, meio);
        if (existente == null) {
            pagamentos.inserir(new Pagamento(inscricaoId, cobranca.id(), valor, meio, cobranca.qrCode(), Pagamento.Status.PENDENTE));
        }
        if (cobranca.paga()) {
            confirmar(cobranca.id());
        }
        return pagamentos.daInscricao(inscricaoId).orElseThrow();
    }

    /** @return false for a charge this service does not know */
    public boolean confirmar(String idExterno) {
        Pagamento pagamento = pagamentos.doGateway(idExterno).orElse(null);
        if (pagamento == null) {
            return false;
        }
        if (pagamento.status() == Pagamento.Status.ESTORNADO) {
            LOG.warn("Confirmacao de cobranca ja estornada: {}", idExterno);
            return true;
        }
        pagamentos.marcar(pagamento.inscricaoId(), Pagamento.Status.PAGO);
        eventos.publicar("eventos.pagamento.confirmado", "pagamento-confirmado-" + pagamento.inscricaoId(),
                Map.of("inscricaoId", pagamento.inscricaoId(), "idExterno", idExterno, "valor", pagamento.valor()));
        return true;
    }

    public void estornar(UUID inscricaoId) {
        pagamentos.daInscricao(inscricaoId).filter(p -> p.status() == Pagamento.Status.PAGO).ifPresent(pago -> {
            gateway.estornar(pago.idExterno());
            pagamentos.marcar(inscricaoId, Pagamento.Status.ESTORNADO);
            LOG.info("Inscricao {} estornada", inscricaoId);
        });
    }
}
