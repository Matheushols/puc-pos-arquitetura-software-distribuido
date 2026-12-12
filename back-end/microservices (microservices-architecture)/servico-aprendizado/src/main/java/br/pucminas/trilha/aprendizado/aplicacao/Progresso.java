package br.pucminas.trilha.aprendizado.aplicacao;

import br.pucminas.trilha.aprendizado.dominio.EstruturaDoCurso;
import br.pucminas.trilha.aprendizado.dominio.Matricula;
import br.pucminas.trilha.aprendizado.dominio.ProgressoDaAula;
import br.pucminas.trilha.aprendizado.dominio.RegrasDoProgresso;
import br.pucminas.trilha.aprendizado.eventos.CursoConcluido;
import br.pucminas.trilha.aprendizado.eventos.ProgressoMarcado;
import br.pucminas.trilha.aprendizado.persistencia.Cursos;
import br.pucminas.trilha.aprendizado.persistencia.Matriculas;
import br.pucminas.trilha.aprendizado.persistencia.MinutosDoDia;
import br.pucminas.trilha.aprendizado.progresso.ProgressoNoRedis;
import br.pucminas.trilha.plataforma.erros.NaoEncontradoException;
import br.pucminas.trilha.plataforma.outbox.Publicador;
import br.pucminas.trilha.plataforma.seguranca.Usuario;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * RF08 and RF09 (section 8.3). The ordinary report touches only Redis; a concluded lesson, the 30% mark and the
 * concluded course are written to PostgreSQL at once, with their events in the outbox.
 */
@Service
public class Progresso {

    private final Matriculas matriculas;
    private final Cursos cursos;
    private final MinutosDoDia minutos;
    private final ProgressoNoRedis redis;
    private final Publicador publicador;
    private final Calendario calendario;
    private final TransactionTemplate transacao;

    public Progresso(Matriculas matriculas, Cursos cursos, MinutosDoDia minutos, ProgressoNoRedis redis,
                     Publicador publicador, Calendario calendario, TransactionTemplate transacao) {
        this.matriculas = matriculas;
        this.cursos = cursos;
        this.minutos = minutos;
        this.redis = redis;
        this.publicador = publicador;
        this.calendario = calendario;
        this.transacao = transacao;
    }

    public Situacao registrar(Usuario aluno, UUID matriculaId, String aulaId, int posicaoSegundos) {
        Matricula matricula = matricula(matriculaId);
        matricula.exigirAcessoDe(aluno.id());
        EstruturaDoCurso curso = curso(matricula.cursoId());
        EstruturaDoCurso.Aula aula = curso.aula(aulaId)
                .orElseThrow(() -> new NaoEncontradoException("Aula não encontrada no curso: " + aulaId));

        Map<String, ProgressoDaAula> progresso = new HashMap<>(
                redis.carregar(matriculaId, () -> matriculas.progresso(matriculaId)));
        ProgressoDaAula antes = progresso.getOrDefault(aulaId, ProgressoDaAula.inicio(aulaId));
        ProgressoDaAula depois = antes.avancar(posicaoSegundos, aula.duracaoSegundos());
        progresso.put(aulaId, depois);
        redis.gravar(matriculaId, depois);
        contarParaRepasse(matricula, aula, depois.segundosAssistidos() - antes.segundosAssistidos());

        double percentual = curso.percentual(progresso);
        boolean aulaAcabouDeConcluir = depois.concluida() && !antes.concluida();
        boolean passouDos30 = !matricula.liberouAvaliacao() && percentual >= RegrasDoProgresso.PERCENTUAL_PARA_AVALIAR;
        if (aulaAcabouDeConcluir || passouDos30) {
            transacao.executeWithoutResult(s -> marcarConquistas(aluno, matriculaId, curso, progresso, percentual,
                    aulaAcabouDeConcluir ? depois : null));
        }
        return new Situacao(aulaId, depois.ultimaPosicao(), depois.concluida(), percentual);
    }

    public Continuar continuar(String alunoId, UUID matriculaId) {
        Matricula matricula = matricula(matriculaId);
        matricula.exigirAcessoDe(alunoId);
        EstruturaDoCurso curso = curso(matricula.cursoId());
        Map<String, ProgressoDaAula> progresso = redis.carregar(matriculaId, () -> matriculas.progresso(matriculaId));
        EstruturaDoCurso.Aula proxima = curso.proximaAula(progresso);
        ProgressoDaAula dela = progresso.get(proxima.aulaId());
        int posicao = dela == null || dela.concluida() ? 0 : dela.ultimaPosicao();
        List<Situacao> aulas = curso.aulas().stream().map(a -> {
            ProgressoDaAula p = progresso.getOrDefault(a.aulaId(), ProgressoDaAula.inicio(a.aulaId()));
            return new Situacao(a.aulaId(), p.ultimaPosicao(), p.concluida(),
                    RegrasDoProgresso.percentual(p.assistidosLimitados(a.duracaoSegundos()), a.duracaoSegundos()));
        }).toList();
        return new Continuar(matriculaId, matricula.status().name(), proxima.aulaId(), posicao,
                curso.percentual(progresso), aulas);
    }

    /** RN09: only seconds within the duration of the lesson in the month count for the instructor's payout. */
    private void contarParaRepasse(Matricula matricula, EstruturaDoCurso.Aula aula, int assistidos) {
        if (assistidos <= 0) {
            return;
        }
        LocalDate hoje = calendario.hoje();
        int jaContados = redis.contadosNoMes(matricula.alunoId(), aula.aulaId(), hoje,
                () -> minutos.contadosNoMes(matricula.alunoId(), aula.aulaId(), hoje));
        int contam = RegrasDoProgresso.segundosParaRepasse(assistidos, jaContados, aula.duracaoSegundos());
        redis.contar(matricula.alunoId(), matricula.cursoId(), aula.aulaId(), hoje, contam);
    }

    private void marcarConquistas(Usuario aluno, UUID matriculaId, EstruturaDoCurso curso,
                                  Map<String, ProgressoDaAula> progresso, double percentual, ProgressoDaAula concluida) {
        Matricula matricula = matriculas.buscarParaAlterar(matriculaId).orElseThrow();
        if (concluida != null) {
            matriculas.gravarProgresso(matriculaId, List.of(concluida), calendario.agora());
        }
        if (matricula.atualizarPercentual(percentual)) {
            publicador.publicar(new ProgressoMarcado(matriculaId, matricula.alunoId(), matricula.cursoId(),
                    matricula.percentual()));
        }
        if (concluida != null && curso.todasConcluidas(progresso)) {
            // The whole progress goes to PostgreSQL with the conclusion: wiping Redis cannot undo it (T19).
            matriculas.gravarProgresso(matriculaId, progresso.values(), calendario.agora());
            if (matricula.concluir(calendario.agora())) {
                publicador.publicar(new CursoConcluido(matriculaId, matricula.alunoId(), aluno.nome(),
                        curso.cursoId(), curso.titulo(), curso.instrutorNome(), curso.duracaoTotalSegundos(),
                        LocalDate.ofInstant(matricula.concluidaEm(), Calendario.FUSO)));
            }
        }
        matriculas.salvar(matricula);
    }

    private Matricula matricula(UUID id) {
        return matriculas.buscar(id).orElseThrow(() -> new NaoEncontradoException("Matrícula não encontrada."));
    }

    private EstruturaDoCurso curso(String cursoId) {
        return cursos.buscar(cursoId).orElseThrow(() -> new NaoEncontradoException("Curso desconhecido: " + cursoId));
    }

    public record Situacao(String aulaId, int posicaoSegundos, boolean concluida, double percentual) {
    }

    public record Continuar(UUID matriculaId, String status, String aulaId, int posicaoSegundos, double percentual,
                            List<Situacao> aulas) {
    }
}
