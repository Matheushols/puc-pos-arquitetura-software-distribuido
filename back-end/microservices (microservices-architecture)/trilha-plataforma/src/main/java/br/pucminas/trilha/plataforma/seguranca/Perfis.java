package br.pucminas.trilha.plataforma.seguranca;

/** The realm roles of Keycloak (section 19.1). {@code servico} is the account of the internal calls. */
public final class Perfis {

    public static final String ALUNO = "aluno";
    public static final String INSTRUTOR = "instrutor";
    public static final String ADMIN = "admin";
    public static final String SERVICO = "servico";

    private Perfis() {
    }
}
