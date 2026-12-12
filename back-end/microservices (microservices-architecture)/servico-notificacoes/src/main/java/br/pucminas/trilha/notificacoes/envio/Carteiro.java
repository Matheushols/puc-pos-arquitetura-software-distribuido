package br.pucminas.trilha.notificacoes.envio;

import br.pucminas.trilha.notificacoes.dominio.Mensagem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** Sends through SMTP (Mailpit locally). The log line is the record of the delivery (section 10.1). */
@Component
public class Carteiro {

    private static final Logger LOG = LoggerFactory.getLogger(Carteiro.class);

    private final JavaMailSender smtp;
    private final NotificacoesProperties propriedades;

    public Carteiro(JavaMailSender smtp, NotificacoesProperties propriedades) {
        this.smtp = smtp;
        this.propriedades = propriedades;
    }

    public void enviar(Mensagem mensagem) {
        if (mensagem.para() == null || mensagem.para().isBlank()) {
            LOG.warn("Destinatário sem e-mail, notificação \"{}\" não enviada.", mensagem.assunto());
            return;
        }
        SimpleMailMessage email = new SimpleMailMessage();
        email.setFrom(propriedades.remetente());
        email.setTo(mensagem.para());
        email.setSubject(mensagem.assunto());
        email.setText(mensagem.corpo());
        smtp.send(email);
        LOG.info("E-mail \"{}\" enviado.", mensagem.assunto());
    }
}
