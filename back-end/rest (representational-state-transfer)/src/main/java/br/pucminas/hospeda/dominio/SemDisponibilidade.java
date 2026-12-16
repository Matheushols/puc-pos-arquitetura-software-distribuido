package br.pucminas.hospeda.dominio;

import java.util.List;

/** RN02: some night of the stay had no free unit left. */
public class SemDisponibilidade extends ExcecaoDeNegocio {

    private final List<OpcaoAlternativa> alternativas;

    public SemDisponibilidade(String tipo, List<OpcaoAlternativa> alternativas) {
        super("Não há unidade livre do tipo %s em todas as noites pedidas.".formatted(tipo));
        this.alternativas = List.copyOf(alternativas);
    }

    public List<OpcaoAlternativa> alternativas() {
        return alternativas;
    }
}
