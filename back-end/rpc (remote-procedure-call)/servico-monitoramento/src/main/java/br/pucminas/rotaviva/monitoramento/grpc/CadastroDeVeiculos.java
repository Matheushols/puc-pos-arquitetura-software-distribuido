package br.pucminas.rotaviva.monitoramento.grpc;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import br.pucminas.rotaviva.monitoramento.PropriedadesMonitoramento;
import br.pucminas.rotaviva.plataforma.grpc.FabricaDeCanais;
import br.pucminas.rotaviva.telemetria.v1.EstadoVeiculo;
import br.pucminas.rotaviva.telemetria.v1.PedidoVeiculo;
import br.pucminas.rotaviva.telemetria.v1.TelemetriaGrpc;
import io.grpc.ManagedChannel;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import jakarta.annotation.PreDestroy;

/** Asks Ingestao, the owner of the fleet register, which driver is in each vehicle (ConsultarVeiculo). */
@Component
public class CadastroDeVeiculos {

    private static final Logger log = LoggerFactory.getLogger(CadastroDeVeiculos.class);
    private static final Duration VALIDADE = Duration.ofMinutes(5);
    /** Section 10.1: unary calls from the panel get 500 ms; this one comes from inside the stream loop. */
    private static final long PRAZO_CONSULTA_MS = 500;
    /** Used only when the caller's call has no deadline of its own to propagate. */
    private static final long PRAZO_PADRAO_MS = 2_000;

    private record Lembranca(long motoristaId, Instant validaAte) {
    }

    private final ManagedChannel canal;
    private final TelemetriaGrpc.TelemetriaBlockingStub ingestao;
    private final Map<Integer, Lembranca> motoristas = new ConcurrentHashMap<>();
    private final Clock relogio;

    public CadastroDeVeiculos(FabricaDeCanais canais, PropriedadesMonitoramento propriedades, Clock relogio) {
        this.canal = canais.criar(propriedades.ingestaoAlvo(), List.of(TelemetriaGrpc.getConsultarVeiculoMethod()));
        this.ingestao = TelemetriaGrpc.newBlockingStub(canal);
        this.relogio = relogio;
    }

    /** The vehicle's driver, remembered for 5 minutes; zero when it cannot be known now. */
    public long motoristaDe(int veiculoId) {
        Lembranca lembranca = motoristas.get(veiculoId);
        if (lembranca != null && lembranca.validaAte().isAfter(relogio.instant())) {
            return lembranca.motoristaId();
        }
        try {
            EstadoVeiculo estado = ingestao.withDeadlineAfter(PRAZO_CONSULTA_MS, TimeUnit.MILLISECONDS)
                    .consultarVeiculo(PedidoVeiculo.newBuilder().setVeiculoId(veiculoId).build());
            motoristas.put(veiculoId, new Lembranca(estado.getMotoristaId(), relogio.instant().plus(VALIDADE)));
            return estado.getMotoristaId();
        } catch (StatusRuntimeException e) {
            log.warn("motorista do veiculo {} indisponivel: {}", veiculoId, e.getStatus());
            return lembranca == null ? 0 : lembranca.motoristaId();
        }
    }

    /**
     * Checks that the vehicle exists, inside a server call: the remaining time of the caller's deadline is
     * propagated (section 10.1), and if the caller gives up, this call is cancelled too.
     */
    public Optional<EstadoVeiculo> veiculo(int veiculoId) {
        try {
            return Optional.of(ingestao.withDeadlineAfter(PRAZO_PADRAO_MS, TimeUnit.MILLISECONDS)
                    .consultarVeiculo(PedidoVeiculo.newBuilder().setVeiculoId(veiculoId).build()));
        } catch (StatusRuntimeException e) {
            if (e.getStatus().getCode() == Status.Code.NOT_FOUND) {
                return Optional.empty();
            }
            throw e;
        }
    }

    /** Ingestao forgets nothing on its side, but a changed driver must be seen in at most 5 minutes. */
    public void esquecer(int veiculoId) {
        motoristas.remove(veiculoId);
    }

    @PreDestroy
    void fechar() {
        canal.shutdownNow();
    }
}
