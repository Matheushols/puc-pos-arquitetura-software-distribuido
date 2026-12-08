package br.pucminas.pulso.acesso.api.dto;

import br.pucminas.pulso.acesso.negocio.ListaLocal;

import java.time.Instant;
import java.util.List;

/** RN14: what the turnstile keeps to decide offline. No CPF, phone or e-mail. */
public record ListaLocalResponse(String catraca, Long unidadeId, Instant geradaEm, int atualizarEmSegundos,
                                 List<Liberado> alunos) {

    private static final int INTERVALO_DE_ATUALIZACAO = 300;

    public static ListaLocalResponse de(ListaLocal lista) {
        return new ListaLocalResponse(lista.catraca(), lista.unidadeId(), lista.geradaEm(), INTERVALO_DE_ATUALIZACAO,
                lista.alunos().stream()
                        .map(s -> new Liberado(s.alunoId(), s.carteirinha(), s.primeiroNome(), s.faixaHorario()))
                        .toList());
    }

    public record Liberado(Long alunoId, String carteirinha, String primeiroNome, String faixaHorario) {
    }
}
