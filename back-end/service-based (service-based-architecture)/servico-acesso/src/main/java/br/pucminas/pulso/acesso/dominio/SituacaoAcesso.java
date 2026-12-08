package br.pucminas.pulso.acesso.dominio;

import java.util.List;

/** One row of acesso.vw_situacao_acesso: everything the decision needs about a student. */
public record SituacaoAcesso(Long alunoId, String primeiroNome, String carteirinha, String statusMatricula,
                             String faixaHorario, List<Long> unidadesPermitidas, boolean bloqueadoFinanceiro,
                             boolean emDia) {

    public boolean matriculaAtiva() {
        return "ATIVA".equals(statusMatricula);
    }

    public boolean matriculaCongelada() {
        return "CONGELADA".equals(statusMatricula);
    }

    public boolean permiteUnidade(Long unidadeId) {
        return unidadesPermitidas.contains(unidadeId);
    }
}
