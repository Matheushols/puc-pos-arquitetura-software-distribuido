package br.pucminas.trilha.aprendizado.dominio;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Local copy of the course, kept by catalog events: what Aprendizado needs to judge progress without asking. */
public record EstruturaDoCurso(String cursoId, int versao, String titulo, String instrutorNome, boolean publicado,
                               List<Aula> aulas) {

    public record Aula(String aulaId, int ordem, int duracaoSegundos) {
    }

    public Optional<Aula> aula(String aulaId) {
        return aulas.stream().filter(a -> a.aulaId().equals(aulaId)).findFirst();
    }

    public int duracaoTotalSegundos() {
        return aulas.stream().mapToInt(Aula::duracaoSegundos).sum();
    }

    /** RN08: every lesson of the current version concluded. */
    public boolean todasConcluidas(Map<String, ProgressoDaAula> progresso) {
        return aulas.stream().allMatch(a -> progresso.containsKey(a.aulaId()) && progresso.get(a.aulaId()).concluida());
    }

    public double percentual(Map<String, ProgressoDaAula> progresso) {
        Map<String, Aula> porId = aulas.stream().collect(Collectors.toMap(Aula::aulaId, Function.identity()));
        long assistidos = progresso.values().stream()
                .filter(p -> porId.containsKey(p.aulaId()))
                .mapToLong(p -> p.assistidosLimitados(porId.get(p.aulaId()).duracaoSegundos()))
                .sum();
        return RegrasDoProgresso.percentual(assistidos, duracaoTotalSegundos());
    }

    /** "Continue where I stopped": the first lesson not concluded, or the last one if all are. */
    public Aula proximaAula(Map<String, ProgressoDaAula> progresso) {
        return aulas.stream()
                .filter(a -> !progresso.containsKey(a.aulaId()) || !progresso.get(a.aulaId()).concluida())
                .findFirst()
                .orElse(aulas.getLast());
    }
}
