package br.pucminas.hospeda.webhooks;

import br.pucminas.hospeda.persistencia.ParceiroRepository;
import br.pucminas.hospeda.plataforma.PropriedadesHospeda;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** Section 12: after the last attempt, the partner's technical contact gets an e-mail (Mailpit in Compose). */
@Component
class AvisoPorEmail implements AvisoAoParceiro {

    private static final Logger log = LoggerFactory.getLogger(AvisoPorEmail.class);

    private final JavaMailSender email;
    private final ParceiroRepository parceiros;
    private final String remetente;

    AvisoPorEmail(JavaMailSender email, ParceiroRepository parceiros, PropriedadesHospeda propriedades) {
        this.email = email;
        this.parceiros = parceiros;
        this.remetente = propriedades.webhooks().emailRemetente();
    }

    @Override
    public void entregaDesistida(String parceiroId, String url, String evento, int tentativas) {
        parceiros.buscar(parceiroId).ifPresent(parceiro -> {
            SimpleMailMessage mensagem = new SimpleMailMessage();
            mensagem.setFrom(remetente);
            mensagem.setTo(parceiro.email());
            mensagem.setSubject("Hospeda: não conseguimos entregar um webhook");
            mensagem.setText("""
                    Olá, %s.

                    Tentamos entregar o evento %s em %s %d vezes, sem resposta 2xx, e desistimos dessa entrega.
                    Confira se a URL está no ar e consulte a reserva pela API para sincronizar o seu sistema.

                    Hospeda
                    """.formatted(parceiro.nome(), evento, url, tentativas));
            try {
                email.send(mensagem);
            } catch (MailException e) {
                // The delivery is already marked as given up; a missing e-mail must not undo that.
                log.warn("E-mail de webhook desistido não enviado para o parceiro {}: {}", parceiroId,
                        e.getMessage());
            }
        });
    }
}
