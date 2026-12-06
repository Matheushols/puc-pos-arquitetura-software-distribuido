package br.pucminas.lastro.pipeline.mensagens;

import br.pucminas.lastro.pipeline.nucleo.Desviado;

/** An entry diverted to the quarantine, with the reason (RN08, RN09). */
public record Rejeicao(int linha, String conteudoOriginal, String motivo) implements Desviado {
}
