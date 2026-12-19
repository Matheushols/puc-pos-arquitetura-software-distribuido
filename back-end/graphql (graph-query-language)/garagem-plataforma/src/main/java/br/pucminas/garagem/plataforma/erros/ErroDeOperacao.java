package br.pucminas.garagem.plataforma.erros;

/**
 * Technical or access error: goes to the {@code errors} list with a code (section 19.3). Business errors the user can
 * fix in a mutation never use it: they are data, in {@code payload.erros}.
 */
public class ErroDeOperacao extends RuntimeException {

    private final String codigo;

    public ErroDeOperacao(String codigo, String mensagem) {
        super(mensagem, null, false, false);
        this.codigo = codigo;
    }

    public static ErroDeOperacao semLogin() {
        return new ErroDeOperacao("UNAUTHENTICATED", "Faça login para continuar");
    }

    public static ErroDeOperacao semPermissao(String mensagem) {
        return new ErroDeOperacao("FORBIDDEN", mensagem);
    }

    public static ErroDeOperacao entradaInvalida(String mensagem) {
        return new ErroDeOperacao("BAD_USER_INPUT", mensagem);
    }

    public String codigo() {
        return codigo;
    }
}
