package br.pucminas.martelo.dominio;

public class ErroDePregao extends RuntimeException {

    private final CodigoErro codigo;

    public ErroDePregao(CodigoErro codigo) {
        super(codigo.mensagem());
        this.codigo = codigo;
    }

    public CodigoErro codigo() {
        return codigo;
    }
}
