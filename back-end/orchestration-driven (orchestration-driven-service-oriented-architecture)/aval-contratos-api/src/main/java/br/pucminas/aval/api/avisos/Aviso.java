package br.pucminas.aval.api.avisos;

import java.util.UUID;

/**
 * Sent by Crédito and Contratos to the configured notice URL. They do not know a flow is waiting for it: the business
 * service that receives it turns it into a signal (section 25).
 *
 * @param aprovada   only for {@link TipoAviso#DECISAO_ANALISTA}
 * @param parecer    only for {@link TipoAviso#DECISAO_ANALISTA}
 * @param envelopeId only for {@link TipoAviso#ASSINATURA_CONCLUIDA}
 */
public record Aviso(UUID pedidoId, TipoAviso tipo, Boolean aprovada, String parecer, String envelopeId) {

    public static Aviso decisaoAnalista(UUID pedidoId, boolean aprovada, String parecer) {
        return new Aviso(pedidoId, TipoAviso.DECISAO_ANALISTA, aprovada, parecer, null);
    }

    public static Aviso assinaturaConcluida(UUID pedidoId, String envelopeId) {
        return new Aviso(pedidoId, TipoAviso.ASSINATURA_CONCLUIDA, null, null, envelopeId);
    }
}
