package br.pucminas.bloco.casosdeuso.reserva;

import br.pucminas.bloco.casosdeuso.comum.SaidaComum;
import br.pucminas.bloco.entidades.StatusReserva;

public interface SaidaCancelamento extends SaidaComum {

    void apresentar(RespostaCancelamento resposta);

    void reservaNaoCancelavel(StatusReserva status);
}
