package br.pucminas.pulso.acesso.dominio;

/** Why the turnstile said no (RN12), with the text shown on its display. */
public enum Motivo {
    CARTEIRINHA_DESCONHECIDA("Carteirinha não reconhecida"),
    MATRICULA_INATIVA("Procure a recepção"),
    MATRICULA_CONGELADA("Matrícula congelada"),
    UNIDADE_NAO_PERMITIDA("Plano não vale nesta unidade"),
    FORA_DO_HORARIO("Fora do horário do plano"),
    INADIMPLENCIA("Procure a recepção"),
    PASSAGEM_DUPLA("Entrada já registrada");

    private final String mensagemVisor;

    Motivo(String mensagemVisor) {
        this.mensagemVisor = mensagemVisor;
    }

    public String mensagemVisor() {
        return mensagemVisor;
    }
}
