package br.pucminas.bloco.casosdeuso.portas;

import br.pucminas.bloco.entidades.UnidadeId;

/**
 * Tells the residents of a unit. The use cases only know the unit: names and e-mail addresses stay in the
 * adapter (section 17, personal data).
 */
public interface Notificador {

    void cobrancaEmitida(UnidadeId unidade, AvisoDeCobranca aviso);
}
