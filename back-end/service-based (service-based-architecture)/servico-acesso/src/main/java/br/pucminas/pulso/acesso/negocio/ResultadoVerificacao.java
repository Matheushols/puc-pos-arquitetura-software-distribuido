package br.pucminas.pulso.acesso.negocio;

import br.pucminas.pulso.acesso.dominio.Decisao;
import br.pucminas.pulso.acesso.dominio.SituacaoAcesso;

import java.util.Optional;

/** The decision and the student it was about, when the card was known. */
public record ResultadoVerificacao(Decisao decisao, Optional<SituacaoAcesso> aluno) {
}
