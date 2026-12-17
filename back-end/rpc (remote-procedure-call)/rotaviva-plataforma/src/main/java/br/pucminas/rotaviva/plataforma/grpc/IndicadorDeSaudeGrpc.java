package br.pucminas.rotaviva.plataforma.grpc;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;

/** /actuator/health is DOWN while the gRPC server is not serving (Compose healthcheck, section 20.3). */
public class IndicadorDeSaudeGrpc implements HealthIndicator {

    private final ServidorGrpc servidor;

    public IndicadorDeSaudeGrpc(ServidorGrpc servidor) {
        this.servidor = servidor;
    }

    @Override
    public Health health() {
        return servidor.isRunning()
                ? Health.up().withDetail("porta", servidor.porta()).build()
                : Health.down().build();
    }
}
