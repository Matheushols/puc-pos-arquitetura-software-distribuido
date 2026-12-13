package br.pucminas.navalha.web.tela;

import br.pucminas.navalha.modelo.dados.ColunaAgenda;

import java.util.List;

public record ColunaDTO(String profissional, boolean trabalha, List<CelulaDTO> celulas) {

    public static ColunaDTO de(ColunaAgenda c) {
        return new ColunaDTO(c.profissional(), c.trabalha(), c.celulas().stream().map(CelulaDTO::de).toList());
    }
}
