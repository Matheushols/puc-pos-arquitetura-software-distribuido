package br.pucminas.martelo.tempo_real;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** The numbers of sections 10, 11 and 18. */
@ConfigurationProperties("martelo.tempo-real")
public record PropriedadesTempoReal(
        List<String> origens,
        @DefaultValue("15s") Duration ping,
        @DefaultValue("30s") Duration semPong,
        @DefaultValue("5s") Duration envio,
        @DefaultValue("524288") int bufferBytes,
        @DefaultValue("4096") int mensagemMaxima,
        @DefaultValue("2s") Duration saida) {
}
