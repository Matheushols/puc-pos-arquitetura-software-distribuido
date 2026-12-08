package br.pucminas.pulso.aulas.dominio;

/**
 * What RN07 needs about a student, read from matriculas.vw_matricula_vigente and financeiro.vw_bloqueio.
 * statusMatricula is null when there is no enrollment in force.
 */
public record SituacaoParaReserva(String statusMatricula, String abrangencia, String faixaHorario, Long unidadeBaseId,
                                  boolean bloqueadoFinanceiro) {

    public boolean matriculaAtiva() {
        return "ATIVA".equals(statusMatricula);
    }

    public boolean permiteUnidade(Long unidadeId) {
        return !"UNIDADE".equals(abrangencia) || unidadeBaseId.equals(unidadeId);
    }
}
