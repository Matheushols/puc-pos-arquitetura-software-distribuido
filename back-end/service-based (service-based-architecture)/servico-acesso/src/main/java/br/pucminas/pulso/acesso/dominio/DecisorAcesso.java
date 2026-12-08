package br.pucminas.pulso.acesso.dominio;

import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.Optional;

/** RN12: checks in order and stops at the first reason to deny. Pure Java, no Spring and no database. */
public final class DecisorAcesso {

    private final Duration janelaPassagemDupla;

    public DecisorAcesso(Duration janelaPassagemDupla) {
        this.janelaPassagemDupla = janelaPassagemDupla;
    }

    public Decisao decidir(Optional<SituacaoAcesso> aluno, Long unidadeDaCatraca, ZonedDateTime agoraNaUnidade,
                           Optional<Instant> ultimaLiberada) {
        if (aluno.isEmpty()) {
            return Decisao.negada(Motivo.CARTEIRINHA_DESCONHECIDA);
        }
        SituacaoAcesso situacao = aluno.get();
        if (!situacao.matriculaAtiva()) {
            return Decisao.negada(situacao.matriculaCongelada() ? Motivo.MATRICULA_CONGELADA : Motivo.MATRICULA_INATIVA);
        }
        if (!situacao.permiteUnidade(unidadeDaCatraca)) {
            return Decisao.negada(Motivo.UNIDADE_NAO_PERMITIDA);
        }
        if (!HorarioDoPlano.permite(situacao.faixaHorario(), agoraNaUnidade)) {
            return Decisao.negada(Motivo.FORA_DO_HORARIO);
        }
        if (situacao.bloqueadoFinanceiro()) {
            return Decisao.negada(Motivo.INADIMPLENCIA);
        }
        if (ultimaLiberada.filter(ultima -> passouHaMenosDe(ultima, agoraNaUnidade.toInstant())).isPresent()) {
            return Decisao.negada(Motivo.PASSAGEM_DUPLA);
        }
        return Decisao.liberada(situacao.emDia() ? null : Aviso.MENSALIDADE_EM_ATRASO);
    }

    private boolean passouHaMenosDe(Instant ultima, Instant agora) {
        return Duration.between(ultima, agora).compareTo(janelaPassagemDupla) < 0;
    }
}
