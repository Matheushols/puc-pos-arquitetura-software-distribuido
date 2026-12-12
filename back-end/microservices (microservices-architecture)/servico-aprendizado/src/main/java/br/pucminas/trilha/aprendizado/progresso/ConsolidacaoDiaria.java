package br.pucminas.trilha.aprendizado.progresso;

import br.pucminas.trilha.aprendizado.aplicacao.Calendario;
import br.pucminas.trilha.aprendizado.eventos.MinutosAssistidosDoDia;
import br.pucminas.trilha.aprendizado.persistencia.MinutosDoDia;
import br.pucminas.trilha.plataforma.outbox.Publicador;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;

/**
 * Section 16: instead of the 2,700 progress writes per second, Repasses receives one event per student and course
 * a day, after midnight, already limited by RN09.
 */
@Component
public class ConsolidacaoDiaria {

    private final GravacaoPeriodica gravacao;
    private final MinutosDoDia minutos;
    private final Publicador publicador;
    private final Calendario calendario;
    private final TransactionTemplate transacao;

    public ConsolidacaoDiaria(GravacaoPeriodica gravacao, MinutosDoDia minutos, Publicador publicador,
                              Calendario calendario, TransactionTemplate transacao) {
        this.gravacao = gravacao;
        this.minutos = minutos;
        this.publicador = publicador;
        this.calendario = calendario;
        this.transacao = transacao;
    }

    @Scheduled(cron = "${trilha.aprendizado.consolidacao-cron:0 10 0 * * *}", zone = "America/Sao_Paulo")
    public void consolidarOntem() {
        consolidar(calendario.hoje().minusDays(1));
    }

    /** @return how many events were published; zero if the day had already been consolidated */
    public int consolidar(LocalDate dia) {
        gravacao.gravarMinutos();
        Integer publicados = transacao.execute(s -> {
            if (!minutos.marcarConsolidado(dia, calendario.agora())) {
                return 0;
            }
            var totais = minutos.totais(dia);
            totais.forEach(t -> publicador.publicar(
                    new MinutosAssistidosDoDia(t.alunoId(), t.cursoId(), dia, t.segundos(), t.origem())));
            return totais.size();
        });
        return publicados == null ? 0 : publicados;
    }
}
