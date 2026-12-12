package br.pucminas.trilha.catalogo.eventos;

import br.pucminas.trilha.catalogo.dominio.Aula;
import br.pucminas.trilha.catalogo.dominio.Curso;
import br.pucminas.trilha.catalogo.dominio.Modulo;

import java.util.ArrayList;
import java.util.List;

/** Builds the events of a course from its current state. */
public final class EventosDoCurso {

    private EventosDoCurso() {
    }

    public static CursoPublicado publicado(Curso curso) {
        return new CursoPublicado(curso.id(), curso.versao(), curso.instrutorId(), curso.instrutorNome(),
                curso.conteudo().titulo(), curso.conteudo().descricao(), curso.conteudo().categoria(),
                curso.conteudo().nivel().name(), curso.precoAvulso(), curso.duracaoTotalSegundos(), aulas(curso));
    }

    public static CursoAtualizado atualizado(Curso curso) {
        return new CursoAtualizado(curso.id(), curso.versao(), curso.instrutorId(), curso.instrutorNome(),
                curso.conteudo().titulo(), curso.conteudo().descricao(), curso.conteudo().categoria(),
                curso.conteudo().nivel().name(), curso.precoAvulso(), curso.duracaoTotalSegundos(), aulas(curso));
    }

    public static CursoDespublicado despublicado(Curso curso) {
        return new CursoDespublicado(curso.id(), curso.versao());
    }

    private static List<AulaDoCurso> aulas(Curso curso) {
        List<AulaDoCurso> aulas = new ArrayList<>();
        List<Modulo> modulos = curso.modulos();
        for (int m = 0; m < modulos.size(); m++) {
            List<Aula> doModulo = modulos.get(m).aulas();
            for (int a = 0; a < doModulo.size(); a++) {
                Aula aula = doModulo.get(a);
                aulas.add(new AulaDoCurso(aula.id(), m + 1, a + 1, aula.titulo(), aula.duracaoSegundos()));
            }
        }
        return aulas;
    }
}
