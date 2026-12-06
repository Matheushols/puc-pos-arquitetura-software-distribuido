package br.pucminas.lastro.api.dto;

import br.pucminas.lastro.dominio.StatusImportacao;

/** Body of the 202: the client polls the Location until the status is CONCLUIDA or FALHOU. */
public record ImportacaoAceitaResponse(long id, StatusImportacao status) {
}
