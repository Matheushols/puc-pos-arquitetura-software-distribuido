package br.pucminas.pulso.catraca;

import java.time.Instant;
import java.util.List;

/** RN14: the students allowed in this unit, as downloaded from the Acesso service. No CPF (section 17). */
public record ListaLocal(String catraca, Long unidadeId, Instant geradaEm, int atualizarEmSegundos, List<Liberado> alunos) {

    public static ListaLocal vazia(String catraca) {
        return new ListaLocal(catraca, null, Instant.EPOCH, 300, List.of());
    }

    public record Liberado(Long alunoId, String carteirinha, String primeiroNome, String faixaHorario) {
    }
}
