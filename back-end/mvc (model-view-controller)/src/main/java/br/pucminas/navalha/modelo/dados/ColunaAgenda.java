package br.pucminas.navalha.modelo.dados;

import java.util.List;

public record ColunaAgenda(long profissionalId, String profissional, boolean trabalha, List<CelulaAgenda> celulas) {
}
