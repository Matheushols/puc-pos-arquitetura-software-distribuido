package br.pucminas.garagem.plataforma.identidade;

import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * Internal headers the gateway fills from the verified token (section 20, API2). They can be trusted because the
 * subgraphs are reachable only from the internal network and the gateway never forwards the client's own headers.
 */
public final class CabecalhosInternos {

    public static final String USUARIO = "x-garagem-usuario";
    public static final String PAPEIS = "x-garagem-papeis";
    public static final String VENDEDOR = "x-garagem-vendedor";

    private CabecalhosInternos() {
    }

    public static Identidade ler(UnaryOperator<String> cabecalho) {
        UUID usuario = uuid(cabecalho.apply(USUARIO));
        if (usuario == null) {
            return Identidade.VISITANTE;
        }
        return new Identidade(usuario, papeis(cabecalho.apply(PAPEIS)), uuid(cabecalho.apply(VENDEDOR)));
    }

    private static Set<String> papeis(String lista) {
        if (lista == null) {
            return Set.of();
        }
        return Arrays.stream(lista.split(",")).map(String::trim).filter(papel -> !papel.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    private static UUID uuid(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(texto.trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
