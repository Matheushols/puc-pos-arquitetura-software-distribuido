package br.pucminas.rotaviva.ingestao;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param mensagensPorSegundo  sustained rate of one tracker; above it the stream ends with RESOURCE_EXHAUSTED
 * @param rajadaMaxima         burst a tracker may send at once: the 2,000 positions it stores without signal (RN03)
 * @param toleranciaNoFuturo   positions dated further ahead than this are invalid (tracker clock broken)
 * @param limiteAssinante      messages waiting for a slow subscriber before its stream is ended
 * @param periodoTrajeto       longest interval of one ConsultarTrajeto
 * @param retencaoMeses        monthly partitions older than this are detached for archiving (section 18)
 * @param chaveCifra           AES-256 key in base64 for the drivers' personal data
 */
@ConfigurationProperties("rotaviva.ingestao")
public record PropriedadesIngestao(
        @DefaultValue("10") int mensagensPorSegundo,
        @DefaultValue("2000") int rajadaMaxima,
        @DefaultValue("5m") Duration toleranciaNoFuturo,
        @DefaultValue("100000") int limiteAssinante,
        @DefaultValue("24h") Duration periodoTrajeto,
        @DefaultValue("13") int retencaoMeses,
        String chaveCifra) {
}
