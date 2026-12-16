package br.pucminas.bloco.casosdeuso.cadastro;

import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import br.pucminas.bloco.entidades.CondominioId;

public record PedidoConsultaUnidades(Solicitante solicitante, CondominioId condominio) {
}
