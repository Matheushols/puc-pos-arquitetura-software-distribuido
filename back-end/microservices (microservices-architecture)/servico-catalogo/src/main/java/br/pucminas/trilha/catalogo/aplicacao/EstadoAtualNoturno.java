package br.pucminas.trilha.catalogo.aplicacao;

import br.pucminas.trilha.catalogo.dominio.Curso;
import br.pucminas.trilha.catalogo.eventos.EventosDoCurso;
import br.pucminas.trilha.catalogo.persistencia.RepositorioDeCursos;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Section 9.2: every night the Catalogo publishes the current state of each published course. With the 30 days of
 * retention, a lost search index is rebuilt by reading the topic from the beginning.
 */
@Component
public class EstadoAtualNoturno {

    private final RepositorioDeCursos repositorio;

    public EstadoAtualNoturno(RepositorioDeCursos repositorio) {
        this.repositorio = repositorio;
    }

    @Scheduled(cron = "${trilha.catalogo.estado-atual-cron:0 0 3 * * *}", zone = "America/Sao_Paulo")
    public void publicar() {
        for (Curso curso : repositorio.publicados()) {
            repositorio.salvar(curso, EventosDoCurso.atualizado(curso));
        }
    }
}
