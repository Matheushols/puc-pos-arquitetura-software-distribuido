package br.pucminas.rotaviva.central.canal;

import br.pucminas.rotaviva.central.v1.Ordem;

/** RN11: tells the operator that an order got no answer after the last send. */
public interface EscaladaDeOrdens {

    void escalar(Ordem ordem, int veiculoId);
}
