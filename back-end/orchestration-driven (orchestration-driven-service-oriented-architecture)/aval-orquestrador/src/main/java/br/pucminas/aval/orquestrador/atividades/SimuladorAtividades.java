package br.pucminas.aval.orquestrador.atividades;

import br.pucminas.aval.api.simulador.ParametrosOferta;
import br.pucminas.aval.api.simulador.Simulacao;
import io.temporal.activity.ActivityInterface;

@ActivityInterface
public interface SimuladorAtividades {

    /** The offer, and after the PIX the schedule from the real release day. */
    Simulacao calcularOferta(ParametrosOferta parametros);
}
