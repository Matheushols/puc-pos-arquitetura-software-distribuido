package br.pucminas.navalha.notificacao;

import br.pucminas.navalha.NavalhaProperties;
import br.pucminas.navalha.modelo.dados.DadosEmail;
import br.pucminas.navalha.modelo.eventos.AgendamentoCancelado;
import br.pucminas.navalha.modelo.eventos.AgendamentoConfirmado;
import br.pucminas.navalha.modelo.servicos.ServicoAgenda;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.context.Context;

import java.util.Locale;

/**
 * RF14: confirmation, reminder and cancellation e-mails, written with the Thymeleaf e-mail templates. They are sent
 * after the transaction commits, so a booking that rolled back never gets an e-mail, and a mail server that is down
 * never undoes a booking.
 */
@Component
public class EnvioEmail {

    private static final Logger LOG = LoggerFactory.getLogger(EnvioEmail.class);
    private static final Locale PT_BR = Locale.of("pt", "BR");
    private static final String REMETENTE = "Navalha <nao-responda@navalha.local>";

    private final JavaMailSender correio;
    private final ITemplateEngine templates;
    private final ServicoAgenda agenda;
    private final String urlPublica;

    public EnvioEmail(JavaMailSender correio, ITemplateEngine templates, ServicoAgenda agenda,
                      NavalhaProperties propriedades) {
        this.correio = correio;
        this.templates = templates;
        this.agenda = agenda;
        this.urlPublica = propriedades.urlPublica();
    }

    @Async
    @TransactionalEventListener
    public void aoConfirmar(AgendamentoConfirmado evento) {
        enviarSemFalhar("confirmacao", "Agendamento confirmado", evento.agendamentoId());
    }

    @Async
    @TransactionalEventListener
    public void aoCancelar(AgendamentoCancelado evento) {
        enviarSemFalhar("cancelamento", "Agendamento cancelado", evento.agendamentoId());
    }

    /** Called by the reminder job, which records the reminder only when this returns normally. */
    public void lembrete(long agendamentoId) {
        enviar("lembrete", "Lembrete do seu horário", agenda.dadosParaEmail(agendamentoId));
    }

    private void enviarSemFalhar(String template, String assunto, long agendamentoId) {
        try {
            enviar(template, assunto, agenda.dadosParaEmail(agendamentoId));
        } catch (RuntimeException e) {
            LOG.warn("E-mail '{}' do agendamento {} não enviado", template, agendamentoId, e);
        }
    }

    private void enviar(String template, String assunto, DadosEmail dados) {
        Context contexto = new Context(PT_BR);
        contexto.setVariable("dados", dados);
        contexto.setVariable("linkCancelamento", urlPublica + "/cancelar/" + dados.tokenCancelamento());
        String html = templates.process("email/" + template, contexto);
        try {
            MimeMessage mensagem = correio.createMimeMessage();
            MimeMessageHelper ajudante = new MimeMessageHelper(mensagem, "UTF-8");
            ajudante.setFrom(REMETENTE);
            ajudante.setTo(dados.email());
            ajudante.setSubject(assunto + " - " + dados.salao());
            ajudante.setText(html, true);
            correio.send(mensagem);
        } catch (MessagingException e) {
            throw new MailPreparationFailed(e);
        }
    }

    private static final class MailPreparationFailed extends MailException {
        MailPreparationFailed(Throwable causa) {
            super("Mensagem de e-mail inválida", causa);
        }
    }
}
