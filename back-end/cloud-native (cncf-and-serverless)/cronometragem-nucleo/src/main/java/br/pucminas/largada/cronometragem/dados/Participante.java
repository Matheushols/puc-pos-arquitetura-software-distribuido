package br.pucminas.largada.cronometragem.dados;

import java.util.UUID;

public record Participante(UUID inscricaoId, UUID provaId, int numeroPeito, String chip, String categoria,
                           String nomeCifrado, boolean nomePublico) {
}
