package br.pucminas.trilha.avaliacoes.aplicacao;

import br.pucminas.trilha.avaliacoes.dominio.Avaliacao;
import br.pucminas.trilha.avaliacoes.dominio.NotaDoCurso;
import br.pucminas.trilha.avaliacoes.eventos.NotaDoCursoAtualizada;
import br.pucminas.trilha.avaliacoes.persistencia.RepositorioDeAvaliacoes;
import br.pucminas.trilha.plataforma.erros.NaoEncontradoException;
import br.pucminas.trilha.plataforma.erros.RegraVioladaException;
import br.pucminas.trilha.plataforma.outbox.Publicador;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

/** RN13 and RN14. Every change publishes the new grade of the course, which the Busca uses to sort. */
@Service
public class Avaliacoes {

    private final RepositorioDeAvaliacoes avaliacoes;
    private final Publicador publicador;
    private final Clock relogio;

    public Avaliacoes(RepositorioDeAvaliacoes avaliacoes, Publicador publicador, Clock relogio) {
        this.avaliacoes = avaliacoes;
        this.publicador = publicador;
        this.relogio = relogio;
    }

    @Transactional
    public Avaliacao avaliar(String alunoId, String cursoId, int nota, String comentario) {
        if (!avaliacoes.elegivel(alunoId, cursoId)) {
            throw new RegraVioladaException("Só avalia quem assistiu pelo menos 30% do curso (RN13).");
        }
        avaliacoes.travarCurso(cursoId);
        Avaliacao avaliacao = avaliacoes.doAluno(alunoId, cursoId)
                .map(existente -> {
                    existente.editar(nota, comentario, relogio.instant());
                    return existente;
                })
                .orElseGet(() -> Avaliacao.nova(alunoId, cursoId, nota, comentario, relogio.instant()));
        avaliacoes.salvar(avaliacao);
        publicarNota(cursoId);
        return avaliacao;
    }

    @Transactional
    public Avaliacao ocultar(UUID id) {
        Avaliacao avaliacao = avaliacoes.buscar(id)
                .orElseThrow(() -> new NaoEncontradoException("Avaliação não encontrada."));
        avaliacao.ocultar(relogio.instant());
        avaliacoes.salvar(avaliacao);
        return avaliacao;
    }

    public NotaDoCurso nota(String cursoId) {
        return avaliacoes.nota(cursoId);
    }

    public List<Avaliacao> recentes(String cursoId) {
        return avaliacoes.doCurso(cursoId, 50);
    }

    private void publicarNota(String cursoId) {
        NotaDoCurso nota = avaliacoes.nota(cursoId);
        publicador.publicar(new NotaDoCursoAtualizada(cursoId, nota.nota(), nota.totalAvaliacoes(), nota.novo()));
    }
}
