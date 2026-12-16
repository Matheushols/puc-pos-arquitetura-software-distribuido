package br.pucminas.hospeda.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Section 11.3: collections are always paged by cursor. The cursor is opaque to the partner (base64 of the last
 * key) and the next page comes as a link, so nobody builds it by hand.
 */
public record Pagina<T>(List<T> itens, String proximoCursor, @JsonProperty("_links") Map<String, Link> links) {

    /**
     * @param pedidos   up to {@code limite + 1} rows: the extra one only says there is a next page
     * @param chave     the ordering key of a row, used to build the cursor
     * @param caminho   the collection path, with any filters already in the query string
     */
    public static <E, T> Pagina<T> de(List<E> pedidos, int limite, Function<E, String> chave,
                                      Function<E, T> conversor, String caminho) {
        boolean haMais = pedidos.size() > limite;
        List<E> pagina = haMais ? pedidos.subList(0, limite) : pedidos;
        String cursor = haMais ? codificar(chave.apply(pagina.getLast())) : null;
        Map<String, Link> links = new LinkedHashMap<>();
        String separador = caminho.contains("?") ? "&" : "?";
        links.put("self", Link.para(caminho + separador + "limite=" + limite));
        if (cursor != null) {
            links.put("proxima", Link.para(caminho + separador + "limite=" + limite + "&cursor=" + cursor));
        }
        return new Pagina<>(pagina.stream().map(conversor).toList(), cursor, links);
    }

    public static String codificar(String chave) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(chave.getBytes(StandardCharsets.UTF_8));
    }

    /** Null for the first page; an invalid cursor is a 400. */
    public static String decodificar(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return null;
        }
        try {
            return new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            throw new br.pucminas.hospeda.dominio.RequisicaoInvalida("Cursor de paginação inválido.");
        }
    }
}
