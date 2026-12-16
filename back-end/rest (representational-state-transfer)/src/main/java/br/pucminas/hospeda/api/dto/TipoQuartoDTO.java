package br.pucminas.hospeda.api.dto;

import br.pucminas.hospeda.dominio.TipoQuarto;

public record TipoQuartoDTO(String codigo, String nome, int capacidadeAdultos, Integer quantidade) {

    public static TipoQuartoDTO de(TipoQuarto tipo) {
        return new TipoQuartoDTO(tipo.codigo(), tipo.nome(), tipo.capacidadeAdultos(), tipo.quantidade());
    }

    /** The public showcase does not tell how many rooms the hotel has. */
    public static TipoQuartoDTO vitrine(TipoQuarto tipo) {
        return new TipoQuartoDTO(tipo.codigo(), tipo.nome(), tipo.capacidadeAdultos(), null);
    }
}
