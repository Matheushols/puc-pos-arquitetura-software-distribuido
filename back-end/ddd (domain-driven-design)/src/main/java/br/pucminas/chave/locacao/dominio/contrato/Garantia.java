package br.pucminas.chave.locacao.dominio.contrato;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * Section 9.5: a closed set of guarantees. The lease has one field of this type, not a list, so "more than one
 * guarantee" (forbidden by art. 37, sole paragraph, Lei 8.245/1991) cannot even be written down.
 */
@ValueObject
public sealed interface Garantia permits Caucao, Fianca, SeguroFianca {

    Modalidade modalidade();
}
