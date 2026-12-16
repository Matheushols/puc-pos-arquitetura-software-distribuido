package br.pucminas.hospeda.dominio;

/** The If-Match sent does not name the current version of the booking any more. */
public class VersaoDesatualizada extends ExcecaoDeNegocio {

    private final long versaoAtual;

    public VersaoDesatualizada(long versaoAtual) {
        super("A reserva mudou desde a versão informada. Releia a reserva e tente de novo.");
        this.versaoAtual = versaoAtual;
    }

    public long versaoAtual() {
        return versaoAtual;
    }
}
