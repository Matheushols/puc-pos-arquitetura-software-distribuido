package br.pucminas.rotaviva.monitoramento;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import br.pucminas.rotaviva.monitoramento.regras.RegraDeJornada;

/**
 * @param ingestaoAlvo          gRPC target of Ingestao (client-side round_robin over its instances)
 * @param assinarFrota          opens AcompanharFrota on startup (off in tests that feed positions by hand)
 * @param metadePadraoM         corridor half width when the fence does not say (RN05)
 * @param confirmacoesDesvio    consecutive positions outside before the alert (RN06)
 * @param atrasoMaximoAlertas   older positions are stored but raise no alerts (RN04)
 * @param limiteAssinante       messages waiting for a slow alert subscriber
 */
@ConfigurationProperties("rotaviva.monitoramento")
public record PropriedadesMonitoramento(
        String ingestaoAlvo,
        @DefaultValue("true") boolean assinarFrota,
        @DefaultValue("1000") int metadeLarguraPadraoM,
        @DefaultValue("3") int confirmacoesDesvio,
        @DefaultValue("24h") Duration atrasoMaximoAlertas,
        @DefaultValue("10000") int limiteAssinante,
        @DefaultValue Jornada jornada) {

    public record Jornada(
            @DefaultValue("PT5H30M") Duration limiteDirecaoContinua,
            @DefaultValue("15m") Duration avisoAntes,
            @DefaultValue("30m") Duration pausaMinima,
            @DefaultValue("5") int velocidadeEmMovimentoKmh,
            @DefaultValue("America/Sao_Paulo") String fuso) {

        public RegraDeJornada regra() {
            return new RegraDeJornada(limiteDirecaoContinua, avisoAntes, pausaMinima, velocidadeEmMovimentoKmh);
        }
    }
}
