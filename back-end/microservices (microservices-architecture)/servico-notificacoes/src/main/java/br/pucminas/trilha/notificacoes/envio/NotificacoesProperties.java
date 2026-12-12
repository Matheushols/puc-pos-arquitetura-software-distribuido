package br.pucminas.trilha.notificacoes.envio;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * @param diretorioUrl the Keycloak admin API of the realm, where the service account reads names and e-mails
 * @param remetente    the From of every e-mail
 * @param urlPublica   the address of the gateway, for links in the e-mails
 */
@ConfigurationProperties("trilha.notificacoes")
public record NotificacoesProperties(
        @DefaultValue("http://localhost:8180/admin/realms/trilha") String diretorioUrl,
        @DefaultValue("Trilha <nao-responda@trilha.local>") String remetente,
        @DefaultValue("http://localhost:8080") String urlPublica,
        @DefaultValue("2s") Duration tempoLimite) {
}
