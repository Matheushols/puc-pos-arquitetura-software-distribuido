package br.pucminas.trilha.catalogo.exemplo;

import br.pucminas.trilha.catalogo.dominio.Aula;
import br.pucminas.trilha.catalogo.dominio.Conteudo;
import br.pucminas.trilha.catalogo.dominio.Curso;
import br.pucminas.trilha.catalogo.dominio.Modulo;
import br.pucminas.trilha.catalogo.dominio.Nivel;
import br.pucminas.trilha.catalogo.eventos.EventosDoCurso;
import br.pucminas.trilha.catalogo.persistencia.RepositorioDeCursos;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

/**
 * Section 17.1: "Docker do zero" by Paulo Mendes, 6 modules, 42 lessons, 560 minutes, R$ 197,00. Lesson 42 lasts
 * 840 s, the one Beatriz finishes at 830 s. Created already published, only in the local environment (Compose).
 */
@Component
@ConditionalOnProperty("trilha.catalogo.curso-de-exemplo")
public class CursoDeExemplo implements ApplicationRunner {

    public static final String ID = "docker-do-zero";
    public static final String PAULO = "5f1c2a9e-3b7d-4c8a-9e21-7a4b6d0c1f01";
    private static final List<String> MODULOS = List.of("Primeiros passos", "Imagens", "Volumes", "Redes",
            "Compose", "Rumo à produção");
    private static final int AULAS_POR_MODULO = 7;

    private final RepositorioDeCursos repositorio;
    private final Clock relogio;

    public CursoDeExemplo(RepositorioDeCursos repositorio, Clock relogio) {
        this.repositorio = repositorio;
        this.relogio = relogio;
    }

    @Override
    public void run(ApplicationArguments argumentos) {
        if (repositorio.existe(ID)) {
            return;
        }
        Curso curso = Curso.rascunho(ID, PAULO, "Paulo Mendes", conteudo(), relogio.instant());
        curso.pedirPublicacao(PAULO);
        curso.aprovar(relogio.instant());
        repositorio.salvar(curso, EventosDoCurso.publicado(curso));
    }

    public static Conteudo conteudo() {
        List<Modulo> modulos = new ArrayList<>();
        int numero = 0;
        for (String titulo : MODULOS) {
            List<Aula> aulas = new ArrayList<>();
            for (int i = 1; i <= AULAS_POR_MODULO; i++) {
                numero++;
                aulas.add(new Aula("aula-%02d".formatted(numero), titulo + ", parte " + i, duracao(numero),
                        "vid-docker-%02d".formatted(numero)));
            }
            modulos.add(new Modulo(titulo, aulas));
        }
        return new Conteudo("Docker do zero",
                "Contêineres, imagens, volumes, redes e Compose, do primeiro comando ao ambiente completo.",
                "devops", Nivel.INICIANTE, new BigDecimal("197.00"), modulos);
    }

    /** 40 lessons of 800 s, one of 760 s and the last of 840 s: 33,600 s, the 560 minutes of the example. */
    private static int duracao(int numero) {
        return switch (numero) {
            case 42 -> 840;
            case 41 -> 760;
            default -> 800;
        };
    }
}
