package br.pucminas.aval.fluxo;

import java.util.EnumSet;
import java.util.Set;

/** The request as the customer sees it (section 13.1). */
public enum Situacao {
    EM_ANALISE,
    ANALISE_MANUAL,
    OFERTA_DISPONIVEL,
    AGUARDANDO_ASSINATURA,
    DEPOSITANDO,
    AGUARDANDO_NOVA_CHAVE,
    CONCLUIDO,
    RECUSADO,
    ENCERRADO,
    CANCELADO;

    private static final Set<Situacao> FINAIS = EnumSet.of(CONCLUIDO, RECUSADO, ENCERRADO, CANCELADO);
    private static final Set<Situacao> CANCELAVEIS = EnumSet.of(EM_ANALISE, ANALISE_MANUAL, OFERTA_DISPONIVEL,
            AGUARDANDO_ASSINATURA);

    public boolean finalizada() {
        return FINAIS.contains(this);
    }

    /** RF09: only before the signature. */
    public boolean cancelavel() {
        return CANCELAVEIS.contains(this);
    }
}
