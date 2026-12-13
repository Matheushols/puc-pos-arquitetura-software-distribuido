package br.pucminas.plantao.modelo.servicos;

import br.pucminas.plantao.modelo.entidades.Atendimento;
import br.pucminas.plantao.modelo.entidades.StatusAtendimento;

import java.util.Comparator;
import java.util.List;

/** RN01 and RN02: only waiting patients, by colour and then by the time they entered that colour. */
public final class OrdenadorFila {

    private static final Comparator<Atendimento> ORDEM = Comparator
            .comparing(Atendimento::getCor)
            .thenComparing(Atendimento::getEntradaNaCor)
            .thenComparing(Atendimento::getSenha);

    public List<Atendimento> ordenar(List<Atendimento> atendimentos) {
        return atendimentos.stream()
                .filter(atendimento -> atendimento.getStatus() == StatusAtendimento.AGUARDANDO)
                .sorted(ORDEM)
                .toList();
    }
}
