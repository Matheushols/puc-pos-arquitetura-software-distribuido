package br.pucminas.despacha.nucleo.cep;

import java.util.Comparator;
import java.util.List;

/** A range of ZIP codes of one city, both ends included. */
public record FaixaCep(String cepInicio, String cepFim, String cidade) {

    public boolean contem(String cep) {
        return cep.compareTo(cepInicio) >= 0 && cep.compareTo(cepFim) <= 0;
    }

    /** The table is loaded once; overlapping ranges would make a ZIP code belong to two cities (section 8.3). */
    public static void verificarSemSobreposicao(List<FaixaCep> faixas) {
        List<FaixaCep> ordenadas = faixas.stream().sorted(Comparator.comparing(FaixaCep::cepInicio)).toList();
        for (int i = 0; i < ordenadas.size(); i++) {
            FaixaCep faixa = ordenadas.get(i);
            if (faixa.cepInicio().compareTo(faixa.cepFim()) > 0) {
                throw new IllegalStateException("Faixa de CEP invertida em " + faixa.cidade());
            }
            if (i > 0 && faixa.cepInicio().compareTo(ordenadas.get(i - 1).cepFim()) <= 0) {
                throw new IllegalStateException("Faixas de CEP sobrepostas: %s e %s"
                        .formatted(ordenadas.get(i - 1).cidade(), faixa.cidade()));
            }
        }
    }
}
