package br.pucminas.plantao.apresentacao.triagem;

import java.util.UUID;

/** A patient the nurse can pick: waiting for triage, or already in the queue for a reassessment. */
public record PacienteParaTriagem(UUID atendimentoId, String senha, String nomeExibicao, String detalhe) {

    public String rotulo() {
        return senha + " · " + nomeExibicao;
    }
}
