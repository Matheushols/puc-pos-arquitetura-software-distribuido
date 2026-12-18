package br.pucminas.rotaviva.painel;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param alvo           the edge (Envoy), as a gRPC target
 * @param certificado    client certificate of the panel, without extension; blank means plaintext (tests)
 * @param ca             the test authority that signed the edge certificate
 * @param prazo          deadline of the unary calls
 * @param escutaMaxima   longest time a streaming endpoint keeps listening before answering
 * @param eventosMaximos events collected by one streaming endpoint at most
 */
@ConfigurationProperties("painel")
public record PropriedadesPainel(
        String alvo,
        String certificado,
        String ca,
        @DefaultValue("5s") Duration prazo,
        @DefaultValue("60s") Duration escutaMaxima,
        @DefaultValue("500") int eventosMaximos) {
}
