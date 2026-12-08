package br.pucminas.volta.notificacoes.aplicacao;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.LocalTime;
import java.time.ZoneId;

/** RN17: quiet hours in the users' time zone. */
@ConfigurationProperties("volta.notificacoes")
public record NotificacoesProperties(ZoneId fuso, LocalTime inicioSilencio, LocalTime fimSilencio,
                                     long intervaloEnvioMs) {
}
