package br.pucminas.rotaviva.simulador;

import java.nio.file.Path;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param alvo            the edge (Envoy) the trackers and the app connect to
 * @param caminhoes       trucks besides 1042, numbered from 1001
 * @param intervalo       one position per interval (RN01: 10 s with the ignition on)
 * @param certificados    folder with {@code <vehicle>.crt} and {@code <vehicle>.key}
 * @param ca              the test authority that signed the edge certificate
 * @param tokenApp        MOTORISTA token of the app of truck 1042; blank turns the app off
 * @param certificadoApp  certificate of the app, without extension
 * @param controle        folder of the files written by sem-sinal.sh and desviar.sh
 * @param porLote         positions sent in one EnviarPosicoes call before closing it to read the ResumoEnvio
 * @param buffer          positions kept while without signal (RNF: 2000, about 5 h)
 */
@ConfigurationProperties("simulador")
public record PropriedadesSimulador(
        String alvo,
        @DefaultValue("20") int caminhoes,
        @DefaultValue("10s") Duration intervalo,
        Path certificados,
        Path ca,
        String tokenApp,
        String certificadoApp,
        Path controle,
        @DefaultValue("30") int porLote,
        @DefaultValue("2000") int buffer) {
}
