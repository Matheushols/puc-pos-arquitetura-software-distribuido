package br.pucminas.garagem.interacoes.dominio;

/** Business errors of this subgraph, with the same names as the enum of the schema. */
public enum CodigoErro {
    ANUNCIO_INDISPONIVEL,
    NAO_E_DONO,
    PROPOSTA_ABAIXO_DO_MINIMO,
    PROPOSTA_JA_ABERTA,
    PROPOSTA_ENCERRADA,
    VALOR_INVALIDO,
    TEXTO_NAO_PERMITIDO,
    PERGUNTA_JA_RESPONDIDA,
    NAO_ENCONTRADO
}
