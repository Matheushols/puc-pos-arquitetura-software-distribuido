package br.pucminas.volta.notificacoes.dominio;

import java.util.UUID;

/** What a fact means to one user. Urgent messages ignore the quiet hours (RN17). */
public record Mensagem(UUID usuarioId, String tipo, String texto, boolean urgente) {
}
