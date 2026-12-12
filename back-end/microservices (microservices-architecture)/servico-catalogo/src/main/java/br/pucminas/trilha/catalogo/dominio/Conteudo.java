package br.pucminas.trilha.catalogo.dominio;

import br.pucminas.trilha.plataforma.erros.RegraVioladaException;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** What the instructor edits. RN01: 1 to 20 modules, 1 to 30 lessons each. RN04: price between 29.90 and 997.00. */
public record Conteudo(String titulo, String descricao, String categoria, Nivel nivel, BigDecimal precoAvulso,
                       List<Modulo> modulos) {

    public static final int MAXIMO_DE_MODULOS = 20;
    public static final int MAXIMO_DE_AULAS_POR_MODULO = 30;
    public static final BigDecimal PRECO_MINIMO = new BigDecimal("29.90");
    public static final BigDecimal PRECO_MAXIMO = new BigDecimal("997.00");

    public Conteudo {
        modulos = modulos == null ? List.of() : List.copyOf(modulos);
    }

    void validar() {
        if (titulo == null || titulo.isBlank() || categoria == null || categoria.isBlank() || nivel == null) {
            throw new RegraVioladaException("Título, categoria e nível são obrigatórios.");
        }
        validarPreco();
        if (modulos.isEmpty() || modulos.size() > MAXIMO_DE_MODULOS) {
            throw new RegraVioladaException("Um curso tem de 1 a %d módulos (RN01).".formatted(MAXIMO_DE_MODULOS));
        }
        modulos.forEach(Conteudo::validarModulo);
        validarIdsUnicos();
    }

    public int duracaoTotalSegundos() {
        return modulos.stream().flatMap(modulo -> modulo.aulas().stream()).mapToInt(Aula::duracaoSegundos).sum();
    }

    private void validarPreco() {
        if (precoAvulso == null || precoAvulso.compareTo(PRECO_MINIMO) < 0 || precoAvulso.compareTo(PRECO_MAXIMO) > 0) {
            throw new RegraVioladaException("O preço avulso fica entre R$ 29,90 e R$ 997,00 (RN04).");
        }
    }

    private static void validarModulo(Modulo modulo) {
        if (modulo.aulas().isEmpty() || modulo.aulas().size() > MAXIMO_DE_AULAS_POR_MODULO) {
            throw new RegraVioladaException("Cada módulo tem de 1 a %d aulas (RN01)."
                    .formatted(MAXIMO_DE_AULAS_POR_MODULO));
        }
        for (Aula aula : modulo.aulas()) {
            if (aula.duracaoSegundos() <= 0 || aula.videoId() == null || aula.videoId().isBlank()) {
                throw new RegraVioladaException("Cada aula tem duração em segundos e o id do vídeo (RN01).");
            }
        }
    }

    private void validarIdsUnicos() {
        Set<String> vistos = new HashSet<>();
        modulos.stream().flatMap(modulo -> modulo.aulas().stream()).forEach(aula -> {
            if (!vistos.add(aula.id())) {
                throw new RegraVioladaException("Aula repetida no curso: " + aula.id());
            }
        });
    }
}
