package br.pucminas.trilha.aprendizado.dominio;

import br.pucminas.trilha.plataforma.erros.AcessoNegadoException;

import java.time.Instant;
import java.util.UUID;

/** Section 15.2: the enrollment of a student in a course. The progress lives apart, in {@link ProgressoDaAula}. */
public final class Matricula {

    private final UUID id;
    private final String alunoId;
    private final String cursoId;
    private final String origem;
    private StatusMatricula status;
    private double percentual;
    private boolean liberouAvaliacao;
    private final Instant criadaEm;
    private Instant concluidaEm;

    public Matricula(UUID id, String alunoId, String cursoId, String origem, StatusMatricula status, double percentual,
                     boolean liberouAvaliacao, Instant criadaEm, Instant concluidaEm) {
        this.id = id;
        this.alunoId = alunoId;
        this.cursoId = cursoId;
        this.origem = origem;
        this.status = status;
        this.percentual = percentual;
        this.liberouAvaliacao = liberouAvaliacao;
        this.criadaEm = criadaEm;
        this.concluidaEm = concluidaEm;
    }

    public static Matricula nova(String alunoId, String cursoId, String origem, Instant agora) {
        return new Matricula(UUID.randomUUID(), alunoId, cursoId, origem, StatusMatricula.ATIVA, 0, false, agora, null);
    }

    /** Only the owner watches, and only while the enrollment gives access. A concluded course can be watched again. */
    public void exigirAcessoDe(String aluno) {
        if (!alunoId.equals(aluno)) {
            throw new AcessoNegadoException("A matrícula é de outro aluno.");
        }
        if (status == StatusMatricula.BLOQUEADA || status == StatusMatricula.REVOGADA) {
            throw new AcessoNegadoException("Matrícula " + status.name().toLowerCase() + ": sem acesso ao curso.");
        }
    }

    /** @return true the first time the student passes 30%: the moment of the ProgressoMarcado event (RN13) */
    public boolean atualizarPercentual(double novo) {
        percentual = Math.max(percentual, novo);
        if (!liberouAvaliacao && percentual >= RegrasDoProgresso.PERCENTUAL_PARA_AVALIAR) {
            liberouAvaliacao = true;
            return true;
        }
        return false;
    }

    /** RN08. @return false if it was already concluded */
    public boolean concluir(Instant agora) {
        if (status != StatusMatricula.ATIVA) {
            return false;
        }
        status = StatusMatricula.CONCLUIDA;
        concluidaEm = agora;
        return true;
    }

    public void bloquear() {
        if (status == StatusMatricula.ATIVA) {
            status = StatusMatricula.BLOQUEADA;
        }
    }

    public void desbloquear() {
        if (status == StatusMatricula.BLOQUEADA) {
            status = concluidaEm == null ? StatusMatricula.ATIVA : StatusMatricula.CONCLUIDA;
        }
    }

    /** Refund: the progress is kept, the access is not. @return false if it was already revoked */
    public boolean revogar() {
        if (status == StatusMatricula.REVOGADA) {
            return false;
        }
        status = StatusMatricula.REVOGADA;
        return true;
    }

    public boolean vigente() {
        return status != StatusMatricula.REVOGADA;
    }

    public UUID id() {
        return id;
    }

    public String alunoId() {
        return alunoId;
    }

    public String cursoId() {
        return cursoId;
    }

    public String origem() {
        return origem;
    }

    public StatusMatricula status() {
        return status;
    }

    public double percentual() {
        return percentual;
    }

    public boolean liberouAvaliacao() {
        return liberouAvaliacao;
    }

    public Instant criadaEm() {
        return criadaEm;
    }

    public Instant concluidaEm() {
        return concluidaEm;
    }
}
