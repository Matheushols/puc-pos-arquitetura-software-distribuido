package br.pucminas.bloco.adaptadores.saida.email;

import br.pucminas.bloco.casosdeuso.portas.AvisoDeCobranca;
import br.pucminas.bloco.casosdeuso.portas.Notificador;
import br.pucminas.bloco.entidades.UnidadeId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Sends the boleto by e-mail to the residents of the unit. Names and addresses are read here and never reach the
 * use cases (section 17). A failed e-mail is logged: the charge is already issued and stays issued.
 */
public class NotificadorEmail implements Notificador {

    private static final Logger LOG = LoggerFactory.getLogger(NotificadorEmail.class);
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private record Destinatario(String nome, String email) {
    }

    private final JavaMailSender correio;
    private final JdbcClient jdbc;
    private final String remetente;

    public NotificadorEmail(JavaMailSender correio, JdbcClient jdbc, String remetente) {
        this.correio = correio;
        this.jdbc = jdbc;
        this.remetente = remetente;
    }

    @Override
    public void cobrancaEmitida(UnidadeId unidade, AvisoDeCobranca aviso) {
        for (Destinatario destinatario : destinatarios(unidade)) {
            SimpleMailMessage mensagem = new SimpleMailMessage();
            mensagem.setFrom(remetente);
            mensagem.setTo(destinatario.email());
            mensagem.setSubject("Boleto de " + aviso.competencia().rotulo() + " · " + aviso.condominio()
                    + ", unidade " + aviso.unidade());
            mensagem.setText(texto(destinatario, aviso));
            try {
                correio.send(mensagem);
            } catch (MailException e) {
                LOG.warn("e-mail do boleto da unidade {} não enviado: {}", aviso.unidade(), e.getMessage());
            }
        }
    }

    private List<Destinatario> destinatarios(UnidadeId unidade) {
        return jdbc.sql("select nome, email from condomino where unidade_id = :unidade order by nome")
                .param("unidade", unidade.valor())
                .query((rs, linha) -> new Destinatario(rs.getString("nome"), rs.getString("email"))).list();
    }

    private static String texto(Destinatario destinatario, AvisoDeCobranca aviso) {
        NumberFormat moeda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"));
        return """
                Olá, %s.

                A cota condominial de %s da unidade %s do %s está disponível.

                Valor: %s
                Vencimento: %s
                Linha digitável: %s
                """.formatted(destinatario.nome(), aviso.competencia().rotulo(), aviso.unidade(), aviso.condominio(),
                moeda.format(aviso.valor().valor()), aviso.vencimento().format(DATA), aviso.linhaDigitavel());
    }
}
