package br.pucminas.chave.locacao.dominio.contrato;

import br.pucminas.chave.comum.Dinheiro;
import org.jmolecules.ddd.annotation.ValueObject;

import java.time.Instant;
import java.time.LocalDate;

/** The early termination asked by the tenant, with the penalty computed when it was asked. */
@ValueObject
public record Rescisao(LocalDate devolucao, MotivoRescisao motivo, Dinheiro multa, Instant solicitadaEm) {
}
