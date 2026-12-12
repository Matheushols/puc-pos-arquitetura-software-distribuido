package br.pucminas.navalha.modelo.dados;

import java.util.List;

public record JornadaSemana(long profissionalId, String profissional, List<JornadaDia> dias) {
}
