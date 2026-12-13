package br.pucminas.plantao.modelo.entidades;

/**
 * Section 1.1: the priority colour set by the nurse at triage and its target time. The declaration order is the
 * order of gravity, from the most to the least serious.
 */
public enum Cor {

    VERMELHO("Vermelho", "Emergência", 0),
    LARANJA("Laranja", "Muito urgente", 10),
    AMARELO("Amarelo", "Urgente", 60),
    VERDE("Verde", "Pouco urgente", 120),
    AZUL("Azul", "Não urgente", 240);

    private final String rotulo;
    private final String prioridade;
    private final int tempoAlvoMin;

    Cor(String rotulo, String prioridade, int tempoAlvoMin) {
        this.rotulo = rotulo;
        this.prioridade = prioridade;
        this.tempoAlvoMin = tempoAlvoMin;
    }

    public String rotulo() {
        return rotulo;
    }

    public String prioridade() {
        return prioridade;
    }

    public int tempoAlvoMin() {
        return tempoAlvoMin;
    }

    public boolean maisGraveQue(Cor outra) {
        return ordinal() < outra.ordinal();
    }
}
