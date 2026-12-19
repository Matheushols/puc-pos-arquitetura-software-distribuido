package br.pucminas.garagem.plataforma.teste;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.graphql.test.tester.HttpGraphQlTester;

import br.pucminas.garagem.plataforma.identidade.CabecalhosInternos;

/** Calls a subgraph the way the gateway does: with the internal headers and, for entities, {@code _entities}. */
public final class Pedidos {

    private Pedidos() {
    }

    public static HttpGraphQlTester como(HttpGraphQlTester cliente, UUID usuario, String papeis, UUID vendedor) {
        return cliente.mutate().headers(cabecalhos -> {
            cabecalhos.set(CabecalhosInternos.USUARIO, usuario.toString());
            cabecalhos.set(CabecalhosInternos.PAPEIS, papeis);
            if (vendedor != null) {
                cabecalhos.set(CabecalhosInternos.VENDEDOR, vendedor.toString());
            }
        }).build();
    }

    public static GraphQlTester.Response entidades(GraphQlTester cliente, String tipo, String campos,
            List<Map<String, Object>> representacoes) {
        return cliente.document("query($r: [_Any!]!) { _entities(representations: $r) { ... on "
                + tipo + " { " + campos + " } } }").variable("r", representacoes).execute();
    }

    public static Map<String, Object> representacao(String tipo, String id) {
        return Map.of("__typename", tipo, "id", id);
    }

    /** Needs {@code garagem.contagem-na-resposta=true}. */
    public static int consultasSql(GraphQlTester.Response resposta) {
        return (Integer) resposta.returnResponse().getExtensions().get("consultasSql");
    }
}
