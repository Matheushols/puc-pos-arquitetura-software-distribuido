package br.pucminas.pulso.aulas.api.dto;

import br.pucminas.pulso.aulas.dominio.Modalidade;

public record ModalidadeResponse(Long id, String nome, int duracaoMin) {

    public static ModalidadeResponse de(Modalidade modalidade) {
        return new ModalidadeResponse(modalidade.getId(), modalidade.getNome(), modalidade.getDuracaoMin());
    }
}
