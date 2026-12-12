package br.pucminas.trilha.assinaturas.pagamento;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.Map;
import java.util.UUID;

/**
 * The simulated payment gateway of the MVP. It answers like a real one: later, by a signed webhook to the public
 * route, so the local environment goes through the same path (and the same HMAC check) as production would.
 */
@Component
public class GatewaySimulado implements GatewayDePagamento {

    private static final Logger LOG = LoggerFactory.getLogger(GatewaySimulado.class);

    private final PagamentoProperties propriedades;
    private final TaskScheduler agenda;
    private final Clock relogio;
    private final ObjectMapper json;
    private final RestClient http = RestClient.create();

    public GatewaySimulado(PagamentoProperties propriedades, TaskScheduler agenda, Clock relogio, ObjectMapper json) {
        this.propriedades = propriedades;
        this.agenda = agenda;
        this.relogio = relogio;
        this.json = json;
    }

    @Override
    public String cobrar(UUID cobrancaId, BigDecimal valor, String cartao) {
        String idGateway = "pay_" + UUID.randomUUID().toString().replace("-", "");
        if (propriedades.aprovacaoAutomatica()) {
            boolean aprovada = !propriedades.cartaoRecusado().equals(cartao);
            depoisDoCommit(() -> agenda.schedule(() -> responder(idGateway, aprovada),
                    relogio.instant().plus(propriedades.atrasoDoWebhook())));
        }
        return idGateway;
    }

    @Override
    public void estornar(String idGateway) {
        LOG.info("Estorno simulado de {}.", idGateway);
    }

    private void responder(String idGateway, boolean aprovada) {
        try {
            String corpo = json.writeValueAsString(Map.of("idGateway", idGateway,
                    "situacao", aprovada ? "APROVADA" : "RECUSADA",
                    "motivo", aprovada ? "" : "Cartão recusado pelo emissor"));
            http.post().uri(propriedades.urlDoWebhook())
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(AssinaturaDoWebhook.CABECALHO, AssinaturaDoWebhook.assinar(propriedades.segredoWebhook(), corpo))
                    .body(corpo)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception e) {
            LOG.warn("O gateway simulado não conseguiu entregar o webhook de {}: {}", idGateway, e.getMessage());
        }
    }

    /** The webhook must find the charge already saved. */
    private static void depoisDoCommit(Runnable acao) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            acao.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                acao.run();
            }
        });
    }
}
