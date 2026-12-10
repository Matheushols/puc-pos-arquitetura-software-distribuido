package br.pucminas.plateia.leitor;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

@ConfigurationProperties("plateia.leitor")
public record PropriedadesLeitor(
        String kafkaBootstrap,
        String grupoGravador,
        Duration intervaloEspera,
        String nomeCluster,
        List<String> membros) {
}
