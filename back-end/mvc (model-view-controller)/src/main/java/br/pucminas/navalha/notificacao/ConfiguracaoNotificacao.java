package br.pucminas.navalha.notificacao;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/** E-mails leave the request thread: the page answers without waiting for the mail server. */
@Configuration
@EnableAsync
class ConfiguracaoNotificacao {
}
