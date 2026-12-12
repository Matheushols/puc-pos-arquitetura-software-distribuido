package br.pucminas.trilha.aprendizado.progresso;

import br.pucminas.trilha.aprendizado.dominio.EstruturaDoCurso;
import br.pucminas.trilha.aprendizado.dominio.Matricula;
import br.pucminas.trilha.aprendizado.dominio.ProgressoDaAula;
import br.pucminas.trilha.aprendizado.persistencia.Cursos;
import br.pucminas.trilha.aprendizado.persistencia.Matriculas;
import br.pucminas.trilha.aprendizado.persistencia.MinutosDoDia;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Section 10.2: every 5 minutes the progress and the counted minutes in Redis go to PostgreSQL. */
@Component
public class GravacaoPeriodica {

    private static final Logger LOG = LoggerFactory.getLogger(GravacaoPeriodica.class);
    private static final int LOTE = 500;

    private final ProgressoNoRedis redis;
    private final Matriculas matriculas;
    private final Cursos cursos;
    private final MinutosDoDia minutos;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    public GravacaoPeriodica(ProgressoNoRedis redis, Matriculas matriculas, Cursos cursos, MinutosDoDia minutos,
                             TransactionTemplate transacao, Clock relogio) {
        this.redis = redis;
        this.matriculas = matriculas;
        this.cursos = cursos;
        this.minutos = minutos;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    @Scheduled(fixedDelayString = "${trilha.aprendizado.gravacao-ms:300000}", initialDelay = 10_000)
    public void gravar() {
        gravarProgresso();
        gravarMinutos();
    }

    void gravarProgresso() {
        List<UUID> sujos;
        while (!(sujos = redis.retirarSujos(LOTE)).isEmpty()) {
            for (UUID matriculaId : sujos) {
                Map<String, ProgressoDaAula> progresso = redis.carregar(matriculaId, Map::of);
                if (progresso.isEmpty()) {
                    continue;
                }
                transacao.executeWithoutResult(s -> {
                    matriculas.gravarProgresso(matriculaId, progresso.values(), relogio.instant());
                    matriculas.buscar(matriculaId).map(Matricula::cursoId).flatMap(cursos::buscar)
                            .map((EstruturaDoCurso curso) -> curso.percentual(progresso))
                            .ifPresent(percentual -> matriculas.atualizarPercentual(matriculaId, percentual));
                });
            }
        }
    }

    void gravarMinutos() {
        for (String chave : redis.separarPendentes()) {
            List<MinutosDoDia.Parcela> parcelas = redis.lerPendentes(chave).entrySet().stream().map(e -> {
                String[] partes = e.getKey().split("\\|");
                return new MinutosDoDia.Parcela(partes[0], partes[1], partes[2], LocalDate.parse(partes[3]),
                        e.getValue());
            }).toList();
            transacao.executeWithoutResult(s -> minutos.somar(parcelas));
            redis.apagar(chave);
            LOG.debug("{} parcelas de minutos gravadas no PostgreSQL.", parcelas.size());
        }
    }
}
