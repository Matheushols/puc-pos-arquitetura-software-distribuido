package br.pucminas.trilha.avaliacoes.dominio;

import br.pucminas.trilha.plataforma.erros.RegraVioladaException;

import java.time.Instant;
import java.util.UUID;

/** RN13: one review per student and course, editable. The admin may hide the comment; the grade still counts. */
public final class Avaliacao {

    public static final int TAMANHO_DO_COMENTARIO = 2000;

    private final UUID id;
    private final String alunoId;
    private final String cursoId;
    private int nota;
    private String comentario;
    private Moderacao moderacao;
    private final Instant criadaEm;
    private Instant atualizadaEm;

    public Avaliacao(UUID id, String alunoId, String cursoId, int nota, String comentario, Moderacao moderacao,
                     Instant criadaEm, Instant atualizadaEm) {
        this.id = id;
        this.alunoId = alunoId;
        this.cursoId = cursoId;
        this.nota = nota;
        this.comentario = comentario;
        this.moderacao = moderacao;
        this.criadaEm = criadaEm;
        this.atualizadaEm = atualizadaEm;
    }

    public static Avaliacao nova(String alunoId, String cursoId, int nota, String comentario, Instant agora) {
        validar(nota, comentario);
        return new Avaliacao(UUID.randomUUID(), alunoId, cursoId, nota, comentario, Moderacao.VISIVEL, agora, agora);
    }

    /** Editing shows the comment again: the new text has not been judged. */
    public void editar(int novaNota, String novoComentario, Instant agora) {
        validar(novaNota, novoComentario);
        nota = novaNota;
        comentario = novoComentario;
        moderacao = Moderacao.VISIVEL;
        atualizadaEm = agora;
    }

    public void ocultar(Instant agora) {
        moderacao = Moderacao.OCULTA;
        atualizadaEm = agora;
    }

    private static void validar(int nota, String comentario) {
        if (nota < 1 || nota > 5) {
            throw new RegraVioladaException("A nota vai de 1 a 5.");
        }
        if (comentario != null && comentario.length() > TAMANHO_DO_COMENTARIO) {
            throw new RegraVioladaException("O comentário tem no máximo 2000 caracteres.");
        }
    }

    public String comentarioVisivel() {
        return moderacao == Moderacao.VISIVEL ? comentario : null;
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

    public int nota() {
        return nota;
    }

    public String comentario() {
        return comentario;
    }

    public Moderacao moderacao() {
        return moderacao;
    }

    public Instant criadaEm() {
        return criadaEm;
    }

    public Instant atualizadaEm() {
        return atualizadaEm;
    }
}
