package br.pucminas.chave.comum;

/** E-mail is a generic subdomain (section 7.1): contexts only say who gets which message. */
public interface Notificador {

    void enviar(PessoaId destinatario, String assunto, String texto);
}
