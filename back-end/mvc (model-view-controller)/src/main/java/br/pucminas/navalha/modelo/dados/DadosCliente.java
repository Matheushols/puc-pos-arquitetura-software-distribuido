package br.pucminas.navalha.modelo.dados;

import java.util.Locale;

/** Contact data typed by the client. The e-mail identifies the client in the salon (RN09). */
public record DadosCliente(String nome, String email, String telefone) {

    public DadosCliente {
        nome = nome.strip();
        email = email.strip().toLowerCase(Locale.ROOT);
        telefone = telefone.replaceAll("\\D", "");
    }
}
