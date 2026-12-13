package br.pucminas.navalha.modelo.dados;

import java.time.LocalDate;
import java.util.List;

/** RF06: what the public page of a salon offers, and the days that can be booked (RN04). */
public record PaginaSalao(String slug, String nome, List<OpcaoServico> servicos, List<OpcaoProfissional> profissionais,
                          LocalDate primeiroDia, LocalDate ultimoDia) {
}
