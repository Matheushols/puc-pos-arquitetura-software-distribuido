package br.pucminas.navalha.arquitetura.violacoes.web;

import br.pucminas.navalha.modelo.repositorios.AgendamentoRepository;

/** Deliberately wrong, for T24: a controller reaching the repository instead of a model service. */
public class ControllerQueUsaRepositorio {

    private final AgendamentoRepository agendamentos;

    public ControllerQueUsaRepositorio(AgendamentoRepository agendamentos) {
        this.agendamentos = agendamentos;
    }

    public long total() {
        return agendamentos.count();
    }
}
