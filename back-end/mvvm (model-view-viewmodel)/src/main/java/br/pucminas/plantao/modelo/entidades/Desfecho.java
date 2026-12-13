package br.pucminas.plantao.modelo.entidades;

/** RF07: how a visit ends. */
public enum Desfecho {

    ALTA("Alta"),
    INTERNACAO("Internação"),
    TRANSFERENCIA("Transferência"),
    EVASAO("Evasão");

    private final String rotulo;

    Desfecho(String rotulo) {
        this.rotulo = rotulo;
    }

    public String rotulo() {
        return rotulo;
    }
}
