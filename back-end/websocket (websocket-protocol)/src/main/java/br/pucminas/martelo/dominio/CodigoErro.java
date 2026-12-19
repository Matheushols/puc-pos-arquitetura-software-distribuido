package br.pucminas.martelo.dominio;

/** What goes wrong before a bid is even judged. A judged bid is refused with a {@link MotivoRecusa}. */
public enum CodigoErro {
    NAO_HABILITADO("Você não está habilitado para dar lances neste leilão"),
    SEM_PERMISSAO("Seu perfil não pode executar este comando"),
    MENSAGEM_INVALIDA("Mensagem inválida"),
    FORA_DO_LEILAO("Entre no leilão antes de enviar comandos"),
    LEILAO_NAO_ENCONTRADO("Leilão não encontrado"),
    LOTE_NAO_ENCONTRADO("Lote não encontrado"),
    HABILITACAO_NAO_ENCONTRADA("Habilitação não encontrada"),
    OUTRO_LOTE_EM_PREGAO("Já existe um lote aberto ou pausado neste leilão"),
    LOTE_JA_CADASTRADO("Já existe um lote com este número"),
    ESTADO_INVALIDO("A situação atual não permite esta operação");

    private final String mensagem;

    CodigoErro(String mensagem) {
        this.mensagem = mensagem;
    }

    public String mensagem() {
        return mensagem;
    }
}
