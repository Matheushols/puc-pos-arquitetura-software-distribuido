package br.pucminas.hospeda.api.erros;

import org.springframework.http.HttpStatus;

/**
 * Section 18: every error is a Problem Details (RFC 9457) whose {@code type} is a page of the portal that explains
 * it and how to fix it. 401 and 429 normally come from the gateway, before the request reaches the API.
 */
public enum TipoDeProblema {

    REQUISICAO_INVALIDA(HttpStatus.BAD_REQUEST, "requisicao-invalida", "Requisição inválida"),
    NAO_AUTENTICADO(HttpStatus.UNAUTHORIZED, "nao-autenticado", "Consumidor não identificado"),
    FORA_DO_ESCOPO(HttpStatus.FORBIDDEN, "fora-do-escopo", "Ação fora do escopo do consumidor"),
    RECURSO_INEXISTENTE(HttpStatus.NOT_FOUND, "recurso-inexistente", "Recurso inexistente"),
    METODO_NAO_SUPORTADO(HttpStatus.METHOD_NOT_ALLOWED, "metodo-nao-suportado", "Método não suportado"),
    MIDIA_NAO_SUPORTADA(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "midia-nao-suportada", "Tipo de conteúdo não suportado"),
    SEM_DISPONIBILIDADE(HttpStatus.CONFLICT, "sem-disponibilidade", "Sem disponibilidade"),
    REQUISICAO_EM_ANDAMENTO(HttpStatus.CONFLICT, "requisicao-em-andamento", "Requisição ainda em processamento"),
    VERSAO_DESLIGADA(HttpStatus.GONE, "versao-desligada", "Versão da API desligada"),
    VERSAO_DESATUALIZADA(HttpStatus.PRECONDITION_FAILED, "versao-desatualizada", "Versão do recurso desatualizada"),
    MINIMO_DE_NOITES(HttpStatus.UNPROCESSABLE_ENTITY, "minimo-de-noites", "Estadia abaixo do mínimo de noites"),
    CHAVE_REUTILIZADA(HttpStatus.UNPROCESSABLE_ENTITY, "chave-reutilizada",
            "Chave de idempotência usada em outra requisição"),
    ALTERACAO_NAO_PERMITIDA(HttpStatus.UNPROCESSABLE_ENTITY, "alteracao-nao-permitida", "Alteração não permitida"),
    CAPACIDADE_EXCEDIDA(HttpStatus.UNPROCESSABLE_ENTITY, "capacidade-excedida", "Capacidade do quarto excedida"),
    TRANSICAO_NAO_PERMITIDA(HttpStatus.UNPROCESSABLE_ENTITY, "transicao-nao-permitida",
            "Ação não permitida no estado atual"),
    URL_NAO_PERMITIDA(HttpStatus.UNPROCESSABLE_ENTITY, "url-nao-permitida", "URL de webhook não permitida"),
    PRECONDICAO_OBRIGATORIA(HttpStatus.PRECONDITION_REQUIRED, "precondicao-obrigatoria",
            "Cabeçalho If-Match obrigatório"),
    ERRO_INTERNO(HttpStatus.INTERNAL_SERVER_ERROR, "erro-interno", "Erro interno"),
    INDISPONIVEL_TEMPORARIAMENTE(HttpStatus.SERVICE_UNAVAILABLE, "indisponivel-temporariamente",
            "API indisponível temporariamente");

    private final HttpStatus status;
    private final String slug;
    private final String titulo;

    TipoDeProblema(HttpStatus status, String slug, String titulo) {
        this.status = status;
        this.slug = slug;
        this.titulo = titulo;
    }

    public HttpStatus status() {
        return status;
    }

    public String slug() {
        return slug;
    }

    public String titulo() {
        return titulo;
    }
}
