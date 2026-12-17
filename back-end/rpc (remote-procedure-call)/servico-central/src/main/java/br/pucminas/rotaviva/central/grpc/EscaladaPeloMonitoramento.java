package br.pucminas.rotaviva.central.grpc;

import java.util.List;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import br.pucminas.rotaviva.central.PropriedadesCentral;
import br.pucminas.rotaviva.central.canal.EscaladaDeOrdens;
import br.pucminas.rotaviva.central.v1.Ordem;
import br.pucminas.rotaviva.monitoramento.v1.AlertasGrpc;
import br.pucminas.rotaviva.monitoramento.v1.NovoAlerta;
import br.pucminas.rotaviva.monitoramento.v1.Severidade;
import br.pucminas.rotaviva.monitoramento.v1.TipoAlerta;
import br.pucminas.rotaviva.plataforma.grpc.FabricaDeCanais;
import io.grpc.ManagedChannel;
import io.grpc.StatusRuntimeException;
import jakarta.annotation.PreDestroy;

/** The escalation becomes an alert of Monitoramento, so it reaches the operators with all the others. */
@Component
public class EscaladaPeloMonitoramento implements EscaladaDeOrdens {

    private static final Logger log = LoggerFactory.getLogger(EscaladaPeloMonitoramento.class);
    private static final long PRAZO_MS = 2_000;

    private final ManagedChannel canal;
    private final AlertasGrpc.AlertasBlockingStub alertas;

    public EscaladaPeloMonitoramento(FabricaDeCanais canais, PropriedadesCentral propriedades) {
        // RegistrarAlerta is not idempotent: no automatic retry.
        this.canal = canais.criar(propriedades.monitoramentoAlvo(), List.of());
        this.alertas = AlertasGrpc.newBlockingStub(canal);
    }

    @Override
    public void escalar(Ordem ordem, int veiculoId) {
        try {
            alertas.withDeadlineAfter(PRAZO_MS, TimeUnit.MILLISECONDS).registrarAlerta(NovoAlerta.newBuilder()
                    .setVeiculoId(veiculoId)
                    .setTipo(TipoAlerta.ORDEM_SEM_CONFIRMACAO)
                    .setSeveridade(Severidade.ATENCAO)
                    .setDescricao("Ordem " + ordem.getId() + " sem confirmacao depois de " + ordem.getTentativa()
                            + " envios: ligue para o motorista " + ordem.getMotoristaId())
                    .build());
        } catch (StatusRuntimeException e) {
            log.error("alerta de escalada da ordem {} nao registrado: {}", ordem.getId(), e.getStatus());
        }
    }

    @PreDestroy
    void fechar() {
        canal.shutdownNow();
    }
}
