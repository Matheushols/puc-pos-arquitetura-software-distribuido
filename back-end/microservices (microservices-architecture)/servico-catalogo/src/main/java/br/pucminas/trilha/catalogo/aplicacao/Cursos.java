package br.pucminas.trilha.catalogo.aplicacao;

import br.pucminas.trilha.catalogo.dominio.Aula;
import br.pucminas.trilha.catalogo.dominio.Conteudo;
import br.pucminas.trilha.catalogo.dominio.Curso;
import br.pucminas.trilha.catalogo.dominio.Modulo;
import br.pucminas.trilha.catalogo.eventos.EventosDoCurso;
import br.pucminas.trilha.catalogo.persistencia.RepositorioDeCursos;
import br.pucminas.trilha.plataforma.erros.NaoEncontradoException;
import br.pucminas.trilha.plataforma.seguranca.Usuario;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** The use cases of the Catalogo (RF01, RF02). Each change and its events are saved in one document write. */
@Service
public class Cursos {

    private static final int DESTAQUES = 10;

    private final RepositorioDeCursos repositorio;
    private final Clock relogio;

    public Cursos(RepositorioDeCursos repositorio, Clock relogio) {
        this.repositorio = repositorio;
        this.relogio = relogio;
    }

    public Curso criar(Usuario instrutor, Conteudo conteudo) {
        Curso curso = Curso.rascunho(novoId(conteudo.titulo()), instrutor.id(), instrutor.nome(),
                comIdsDeAula(conteudo), relogio.instant());
        repositorio.salvar(curso);
        return curso;
    }

    public Curso atualizar(String id, Usuario instrutor, Conteudo conteudo) {
        Curso curso = buscarExistente(id);
        Curso.Mudanca mudanca = curso.atualizar(comIdsDeAula(conteudo), instrutor.id());
        if (mudanca == Curso.Mudanca.NOVA_VERSAO) {
            repositorio.salvar(curso, EventosDoCurso.atualizado(curso));
        } else {
            repositorio.salvar(curso);
        }
        return curso;
    }

    public Curso pedirPublicacao(String id, Usuario instrutor) {
        Curso curso = buscarExistente(id);
        curso.pedirPublicacao(instrutor.id());
        repositorio.salvar(curso);
        return curso;
    }

    public Curso aprovar(String id) {
        Curso curso = buscarExistente(id);
        curso.aprovar(relogio.instant());
        repositorio.salvar(curso, EventosDoCurso.publicado(curso));
        return curso;
    }

    public Curso despublicar(String id) {
        Curso curso = buscarExistente(id);
        curso.despublicar();
        repositorio.salvar(curso, EventosDoCurso.despublicado(curso));
        return curso;
    }

    /** A course that is not published exists only for its instructor and the administrator. */
    public Curso consultar(String id, Usuario usuario) {
        Curso curso = buscarExistente(id);
        boolean admin = usuario != null && usuario.admin();
        if (!curso.visivelPara(usuario == null ? null : usuario.id(), admin)) {
            throw new NaoEncontradoException("Curso não encontrado: " + id);
        }
        return curso;
    }

    /** Plan B of the search page when OpenSearch is down (section 9.5). */
    public List<Curso> destaques() {
        return repositorio.publicadosMaisRecentes(DESTAQUES);
    }

    private Curso buscarExistente(String id) {
        return repositorio.buscar(id).orElseThrow(() -> new NaoEncontradoException("Curso não encontrado: " + id));
    }

    /** Lessons sent without an id are new; the ones with an id keep it, and with it the students' progress. */
    private static Conteudo comIdsDeAula(Conteudo conteudo) {
        List<Modulo> modulos = conteudo.modulos().stream()
                .map(modulo -> new Modulo(modulo.titulo(), modulo.aulas().stream()
                        .map(aula -> aula.id() == null || aula.id().isBlank()
                                ? new Aula("aula-" + UUID.randomUUID().toString().substring(0, 8), aula.titulo(),
                                aula.duracaoSegundos(), aula.videoId())
                                : aula)
                        .toList()))
                .toList();
        return new Conteudo(conteudo.titulo(), conteudo.descricao(), conteudo.categoria(), conteudo.nivel(),
                conteudo.precoAvulso(), modulos);
    }

    /** A readable id ("docker-do-zero"), with a suffix when the title is already taken. */
    private String novoId(String titulo) {
        String base = Normalizer.normalize(titulo == null ? "curso" : titulo, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
        String id = base.isBlank() ? "curso" : base;
        while (repositorio.existe(id)) {
            id = base + "-" + UUID.randomUUID().toString().substring(0, 4);
        }
        return id;
    }
}
