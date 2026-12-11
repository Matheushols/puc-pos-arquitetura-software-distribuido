package br.pucminas.aval.api.contratos;

import br.pucminas.aval.api.simulador.Parcela;

import java.time.LocalDate;
import java.util.List;

/** Only sent after the PIX is paid (RN17): the schedule counts from the real release day. */
public record Ativacao(LocalDate liberadoEm, List<Parcela> parcelas) {
}
