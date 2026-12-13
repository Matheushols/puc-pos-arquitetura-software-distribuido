package br.pucminas.plantao.modelo.entidades;

/** RF08 and RN11: a room is free, busy, closed, or without its doctor, who went to the emergency room. */
public enum EstadoConsultorio {

    LIVRE("Livre"),
    OCUPADO("Ocupado"),
    FECHADO("Fechado"),
    DESLOCADO("Médico na emergência");

    private final String rotulo;

    EstadoConsultorio(String rotulo) {
        this.rotulo = rotulo;
    }

    public String rotulo() {
        return rotulo;
    }
}
