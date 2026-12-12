package br.pucminas.trilha.catalogo.eventos;

import br.pucminas.trilha.catalogo.dominio.Curso;
import br.pucminas.trilha.catalogo.exemplo.CursoDeExemplo;
import br.pucminas.trilha.testes.ContratoDeEventos;
import org.junit.jupiter.api.Test;

import java.time.Instant;

/** T24, producer side: every event the Catalogo publishes follows contratos/eventos. */
class ContratoDosEventosTest {

    @Test
    void eventosDoCursoSeguemOContrato() {
        Curso curso = Curso.rascunho(CursoDeExemplo.ID, CursoDeExemplo.PAULO, "Paulo Mendes", CursoDeExemplo.conteudo(),
                Instant.now());
        curso.pedirPublicacao(CursoDeExemplo.PAULO);
        curso.aprovar(Instant.now());

        ContratoDeEventos.verificarPublicacao(EventosDoCurso.publicado(curso));
        ContratoDeEventos.verificarPublicacao(EventosDoCurso.atualizado(curso));
        ContratoDeEventos.verificarPublicacao(EventosDoCurso.despublicado(curso));
    }
}
