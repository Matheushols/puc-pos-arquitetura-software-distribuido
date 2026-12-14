package br.pucminas.chave.locacao.dominio.portas;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.locacao.dominio.contrato.Signatario;

import java.util.Set;

/** Port of the domain: sends the lease to be signed. The answer comes back later as a webhook. */
public interface ProvedorAssinatura {

    /** Returns the provider's id for the signing envelope. */
    String enviarParaAssinatura(ContratoId contratoId, Set<Signatario> signatarios);
}
