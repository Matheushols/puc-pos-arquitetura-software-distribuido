package br.pucminas.bloco.casosdeuso.portas;

import br.pucminas.bloco.entidades.Cobranca;

/** The bank that issues the boletos. Swapping banks means a new adapter, not a new rule (section 10.1). */
public interface GeradorBoletos {

    BoletoRegistrado registrar(Cobranca cobranca);
}
