package br.pucminas.rotaviva.central;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param monitoramentoAlvo gRPC target of Monitoramento (alerts in, escalations out)
 * @param ouvirAlertas      opens AcompanharAlertas on startup, to forward driving-time warnings to the app
 * @param agendarReenvio    checks the orders without confirmation periodically (off in tests)
 * @param reenvioApos       RN11: time without confirmation before sending again
 * @param enviosMaximos     RN11: sends without confirmation before the operator is alerted
 * @param verificacaoACada  how often the orders without confirmation are checked
 * @param limiteAssinante   messages waiting for a slow channel or panel subscriber
 */
@ConfigurationProperties("rotaviva.central")
public record PropriedadesCentral(
        String monitoramentoAlvo,
        @DefaultValue("true") boolean ouvirAlertas,
        @DefaultValue("true") boolean agendarReenvio,
        @DefaultValue("5m") Duration reenvioApos,
        @DefaultValue("3") int enviosMaximos,
        @DefaultValue("10s") Duration verificacaoACada,
        @DefaultValue("1000") int limiteAssinante) {
}
