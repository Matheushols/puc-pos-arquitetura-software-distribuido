package br.pucminas.trilha.notificacoes.dominio;

/** One e-mail, already written, for one recipient. */
public record Mensagem(String para, String assunto, String corpo) {
}
