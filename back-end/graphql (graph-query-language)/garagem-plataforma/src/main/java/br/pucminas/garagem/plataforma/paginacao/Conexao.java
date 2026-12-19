package br.pucminas.garagem.plataforma.paginacao;

import java.util.List;
import java.util.function.Function;

/**
 * Relay connection.
 *
 * @param contagem what is needed to count the total, which only runs when the client asks for {@code totalCount}
 */
public record Conexao<T, C>(List<Aresta<T>> edges, InformacaoDaPagina pageInfo, C contagem) {

    public record Aresta<T>(String cursor, T node) {
    }

    public record InformacaoDaPagina(boolean hasNextPage, String endCursor) {
    }

    /** @param itens up to {@link Pagina#limite()} items: the extra one only signals a next page */
    public static <T, C> Conexao<T, C> montar(List<T> itens, Pagina pagina, Function<T, Cursor> cursor, C contagem) {
        List<Aresta<T>> arestas = itens.stream().limit(pagina.primeiros())
                .map(item -> new Aresta<>(cursor.apply(item).codificar(), item))
                .toList();
        String fim = arestas.isEmpty() ? null : arestas.getLast().cursor();
        return new Conexao<>(arestas, new InformacaoDaPagina(itens.size() > pagina.primeiros(), fim), contagem);
    }
}
