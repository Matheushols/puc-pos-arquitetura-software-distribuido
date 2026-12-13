package br.pucminas.plantao.arquitetura.violacoes.ui;

import br.pucminas.plantao.modelo.servicos.ServicoChamadas;

import java.util.UUID;

/** T22: a View that skips the ViewModel and calls the model. It exists only to show the rule failing. */
public class ViewQueChamaServico {

    private final ServicoChamadas chamadas;

    public ViewQueChamaServico(ServicoChamadas chamadas) {
        this.chamadas = chamadas;
    }

    public void aoClicar(UUID consultorio) {
        chamadas.chamarProximo(consultorio);
    }
}
