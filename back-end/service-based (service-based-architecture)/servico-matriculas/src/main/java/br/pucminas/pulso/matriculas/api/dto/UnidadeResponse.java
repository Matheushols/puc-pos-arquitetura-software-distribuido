package br.pucminas.pulso.matriculas.api.dto;

import br.pucminas.pulso.matriculas.dominio.Unidade;

public record UnidadeResponse(Long id, String nome, String cidade, String fusoHorario) {

    public static UnidadeResponse de(Unidade unidade) {
        return new UnidadeResponse(unidade.getId(), unidade.getNome(), unidade.getCidade(), unidade.getFusoHorario());
    }
}
