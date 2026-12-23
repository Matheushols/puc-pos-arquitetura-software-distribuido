package br.coop.sol.plataforma.erros;

/** A refusal of the business. Its type becomes the type of the Problem Details (RFC 9457) of the response. */
public class RegraViolada extends RuntimeException {

    public enum Natureza { DADOS_INVALIDOS, NAO_ENCONTRADO, CONFLITO, PROIBIDO }

    private final Natureza natureza;
    private final String tipo;

    private RegraViolada(Natureza natureza, String tipo, String mensagem) {
        super(mensagem);
        this.natureza = natureza;
        this.tipo = tipo;
    }

    public static RegraViolada invalida(String tipo, String mensagem) {
        return new RegraViolada(Natureza.DADOS_INVALIDOS, tipo, mensagem);
    }

    public static RegraViolada conflito(String tipo, String mensagem) {
        return new RegraViolada(Natureza.CONFLITO, tipo, mensagem);
    }

    public static RegraViolada naoEncontrada(String mensagem) {
        return new RegraViolada(Natureza.NAO_ENCONTRADO, "nao-encontrado", mensagem);
    }

    public static RegraViolada proibida(String mensagem) {
        return new RegraViolada(Natureza.PROIBIDO, "acesso-negado", mensagem);
    }

    public Natureza natureza() {
        return natureza;
    }

    public String tipo() {
        return tipo;
    }
}
