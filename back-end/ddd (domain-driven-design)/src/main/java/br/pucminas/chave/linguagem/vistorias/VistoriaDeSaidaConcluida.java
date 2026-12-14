package br.pucminas.chave.linguagem.vistorias;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import org.jmolecules.event.annotation.DomainEvent;

import java.time.Instant;
import java.util.List;

/** The exit inspection is closed. Only repairs that are not under dispute go into the deposit settlement (RN-V03). */
@DomainEvent
public record VistoriaDeSaidaConcluida(
        ContratoId contratoId,
        List<ReparoApurado> reparos,
        int reparosContestados,
        Instant concluidaEm) {

    public record ReparoApurado(String descricao, Dinheiro orcamento) {
    }
}
