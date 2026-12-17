package br.pucminas.rotaviva.plataforma.grpc;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import br.pucminas.rotaviva.telemetria.v1.TelemetriaGrpc;

class FabricaDeCanaisTest {

    @Test
    void configuracaoDoServicoEADaSecao10_3ComRoundRobin() {
        Map<String, Object> configuracao = FabricaDeCanais.configuracaoDoServico(
                List.of(TelemetriaGrpc.getConsultarVeiculoMethod()));

        assertThat(configuracao.get("loadBalancingConfig")).isEqualTo(List.of(Map.of("round_robin", Map.of())));
        assertThat(configuracao.get("methodConfig").toString())
                .contains("service=rotaviva.telemetria.v1.Telemetria", "method=ConsultarVeiculo",
                        "maxAttempts=3.0", "initialBackoff=0.1s", "maxBackoff=1s", "backoffMultiplier=2.0",
                        "retryableStatusCodes=[UNAVAILABLE]");
    }
}
