package br.pucminas.garagem.anuncios.persistencia;

import java.util.List;
import java.util.stream.Collectors;

/** PostgreSQL array literal, still sent as a bound parameter. */
final class VetorDeTexto {

    private VetorDeTexto() {
    }

    static String literal(List<String> itens) {
        return itens.stream()
                .map(item -> '"' + item.replace("\\", "\\\\").replace("\"", "\\\"") + '"')
                .collect(Collectors.joining(",", "{", "}"));
    }
}
