package br.pucminas.aval.fluxo;

import java.util.EnumSet;
import java.util.Set;

/** The request as the customer sees it (section 13.1). */
public enum Situacao {
    EM_ANALISE("Pedido em análise"),
    ANALISE_MANUAL("Com um analista"),
    OFERTA_DISPONIVEL("Oferta disponível"),
    AGUARDANDO_ASSINATURA("Contrato enviado para assinatura"),
    DEPOSITANDO("Depositando por PIX"),
    AGUARDANDO_NOVA_CHAVE("Aguardando outra chave PIX"),
    CONCLUIDO("Dinheiro na conta"),
    RECUSADO("Pedido recusado"),
    ENCERRADO("Pedido encerrado"),
    CANCELADO("Pedido cancelado");

    private static final Set<Situacao> FINAIS = EnumSet.of(CONCLUIDO, RECUSADO, ENCERRADO, CANCELADO);
    private static final Set<Situacao> CANCELAVEIS = EnumSet.of(EM_ANALISE, ANALISE_MANUAL, OFERTA_DISPONIVEL,
            AGUARDANDO_ASSINATURA);

    private final String descricao;

    Situacao(String descricao) {
        this.descricao = descricao;
    }

    /** What the customer's timeline shows when the step has no reason of its own. */
    public String descricao() {
        return descricao;
    }

    public boolean finalizada() {
        return FINAIS.contains(this);
    }

    /** RF09: only before the signature. */
    public boolean cancelavel() {
        return CANCELAVEIS.contains(this);
    }
}
