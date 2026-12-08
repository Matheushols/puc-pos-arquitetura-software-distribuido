package br.pucminas.pulso.banco;

/**
 * The four domain services, in the order their migrations must run: a schema can only publish
 * a view over another schema's view once that one exists (Acesso joins Matriculas and Financeiro).
 */
public enum Servico {

    MATRICULAS("matriculas"),
    FINANCEIRO("financeiro"),
    ACESSO("acesso"),
    AULAS("aulas");

    private final String esquema;

    Servico(String esquema) {
        this.esquema = esquema;
    }

    public String esquema() {
        return esquema;
    }

    /** Database user of the service (section 9.2). Local passwords are equal to the user name. */
    public String usuario() {
        return "svc_" + esquema;
    }

    public String senha() {
        return usuario();
    }

    /** Maven module of the service, which keeps its migrations in db/migration/&lt;schema&gt;. */
    public String modulo() {
        return "servico-" + esquema;
    }
}
