package br.pucminas.chave.plataforma.notificacao;

import br.pucminas.chave.comum.Notificador;
import br.pucminas.chave.comum.PessoaId;
import br.pucminas.chave.plataforma.PropriedadesDaPlataforma;
import br.pucminas.chave.plataforma.seguranca.DiretorioDeUsuarios;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** E-mail through SMTP (Mailpit in the Compose file). A failure is thrown, so the event listener is retried. */
@Component
class NotificadorPorEmail implements Notificador {

    private static final Logger LOG = LoggerFactory.getLogger(NotificadorPorEmail.class);

    private final JavaMailSender correio;
    private final DiretorioDeUsuarios diretorio;
    private final String remetente;

    NotificadorPorEmail(JavaMailSender correio, DiretorioDeUsuarios diretorio, PropriedadesDaPlataforma propriedades) {
        this.correio = correio;
        this.diretorio = diretorio;
        this.remetente = propriedades.emailRemetente();
    }

    @Override
    public void enviar(PessoaId destinatario, String assunto, String texto) {
        diretorio.porPessoa(destinatario).ifPresentOrElse(pessoa -> {
            SimpleMailMessage mensagem = new SimpleMailMessage();
            mensagem.setFrom(remetente);
            mensagem.setTo(pessoa.email());
            mensagem.setSubject(assunto);
            mensagem.setText("Olá, " + pessoa.nome() + ".\n\n" + texto + "\n\nChave");
            correio.send(mensagem);
        }, () -> LOG.warn("Pessoa {} sem e-mail cadastrado; aviso '{}' não enviado", destinatario, assunto));
    }
}
