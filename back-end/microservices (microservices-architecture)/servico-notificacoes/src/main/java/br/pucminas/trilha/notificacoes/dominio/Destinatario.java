package br.pucminas.trilha.notificacoes.dominio;

/** Who receives: events carry only ids (section 6.2), the address comes from the identity provider. */
public record Destinatario(String id, String nome, String email) {
}
