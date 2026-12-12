package br.pucminas.trilha.catalogo.dominio;

import br.pucminas.trilha.plataforma.erros.AcessoNegadoException;
import br.pucminas.trilha.plataforma.erros.ConflitoException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * The course is naturally a document (section 10.2): modules and lessons live inside it and are read all at once.
 * Rules RN01 (structure), RN02 (approval and versions) and RN04 (price range) live here.
 */
public final class Curso {

    private final String id;
    private final String instrutorId;
    private final String instrutorNome;
    private Conteudo conteudo;
    private int versao;
    private StatusCurso status;
    private final Instant criadoEm;
    private Instant publicadoEm;

    public Curso(String id, String instrutorId, String instrutorNome, Conteudo conteudo, int versao, StatusCurso status,
                 Instant criadoEm, Instant publicadoEm) {
        this.id = Objects.requireNonNull(id);
        this.instrutorId = Objects.requireNonNull(instrutorId);
        this.instrutorNome = Objects.requireNonNull(instrutorNome);
        this.conteudo = Objects.requireNonNull(conteudo);
        this.versao = versao;
        this.status = Objects.requireNonNull(status);
        this.criadoEm = criadoEm;
        this.publicadoEm = publicadoEm;
    }

    public static Curso rascunho(String id, String instrutorId, String instrutorNome, Conteudo conteudo, Instant agora) {
        conteudo.validar();
        return new Curso(id, instrutorId, instrutorNome, conteudo, 0, StatusCurso.RASCUNHO, agora, null);
    }

    /** RN02: changing a published course creates a new version, which enrolled students start to see. */
    public Mudanca atualizar(Conteudo novo, String quem) {
        exigirDono(quem);
        if (status == StatusCurso.EM_APROVACAO || status == StatusCurso.DESPUBLICADO) {
            throw new ConflitoException("Um curso " + status.descricao() + " não pode ser editado.");
        }
        novo.validar();
        conteudo = novo;
        if (status == StatusCurso.PUBLICADO) {
            versao++;
            return Mudanca.NOVA_VERSAO;
        }
        return Mudanca.RASCUNHO;
    }

    public void pedirPublicacao(String quem) {
        exigirDono(quem);
        if (status != StatusCurso.RASCUNHO) {
            throw new ConflitoException("Só um rascunho pode ser enviado para aprovação.");
        }
        status = StatusCurso.EM_APROVACAO;
    }

    /** RN02: only the administrator publishes. The first published version is 1. */
    public void aprovar(Instant agora) {
        if (status != StatusCurso.EM_APROVACAO) {
            throw new ConflitoException("Só um curso em aprovação pode ser aprovado.");
        }
        status = StatusCurso.PUBLICADO;
        versao = 1;
        publicadoEm = agora;
    }

    public void despublicar() {
        if (status != StatusCurso.PUBLICADO) {
            throw new ConflitoException("Só um curso publicado pode ser retirado do catálogo.");
        }
        status = StatusCurso.DESPUBLICADO;
    }

    public boolean visivelPara(String quem, boolean admin) {
        return status == StatusCurso.PUBLICADO || admin || instrutorId.equals(quem);
    }

    public int duracaoTotalSegundos() {
        return conteudo.duracaoTotalSegundos();
    }

    private void exigirDono(String quem) {
        if (!instrutorId.equals(quem)) {
            throw new AcessoNegadoException("Só o instrutor do curso pode alterá-lo.");
        }
    }

    public String id() {
        return id;
    }

    public String instrutorId() {
        return instrutorId;
    }

    public String instrutorNome() {
        return instrutorNome;
    }

    public Conteudo conteudo() {
        return conteudo;
    }

    public int versao() {
        return versao;
    }

    public StatusCurso status() {
        return status;
    }

    public Instant criadoEm() {
        return criadoEm;
    }

    public Instant publicadoEm() {
        return publicadoEm;
    }

    public BigDecimal precoAvulso() {
        return conteudo.precoAvulso();
    }

    public List<Modulo> modulos() {
        return conteudo.modulos();
    }

    public enum Mudanca { RASCUNHO, NOVA_VERSAO }
}
