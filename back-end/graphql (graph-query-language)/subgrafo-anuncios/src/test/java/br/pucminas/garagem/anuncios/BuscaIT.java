package br.pucminas.garagem.anuncios;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.graphql.test.tester.GraphQlTester;

import br.pucminas.garagem.plataforma.teste.Pedidos;

class BuscaIT extends TesteDeAnuncios {

    private static final Map<String, Object> FILTRO = Map.of("cidade", "Belo Horizonte", "precoMaximo", "70000.00",
            "anoMinimo", 2021, "cambio", "AUTOMATICO");

    /** T01: what the gateway sends to this subgraph for BuscaCelular. */
    @Test
    void buscaCelularUsaDuasConsultas() {
        GraphQlTester.Response resposta = visitante.document("""
                query BuscaCelular($filtro: FiltroAnuncios) {
                  anuncios(filtro: $filtro, first: 20) {
                    edges { node { id titulo preco ano quilometragem cidade fotoCapa { url } vendedor { id } codigoFipe } }
                    pageInfo { hasNextPage endCursor }
                  }
                }""").variable("filtro", FILTRO).execute();

        assertThat(resposta.path("anuncios.edges[*].node.id").entityList(String.class).get()).hasSize(20);
        assertThat(new HashSet<>(resposta.path("anuncios.edges[*].node.vendedor.id").entityList(String.class).get()))
                .hasSize(9);
        assertThat(new HashSet<>(resposta.path("anuncios.edges[*].node.codigoFipe").entityList(String.class).get()))
                .hasSize(14);
        assertThat(Pedidos.consultasSql(resposta)).isEqualTo(2);
    }

    @Test
    void hb20DoExemplo() {
        GraphQlTester.Response resposta = visitante.document("""
                { anuncio(id: "an_7Hq2") { titulo preco ano quilometragem km cambio finalPlaca status
                    fotoCapa { url } fotos(first: 12) { url } } }""").execute();
        resposta.path("anuncio.titulo").entity(String.class).isEqualTo("Hyundai HB20 1.0 Platinum Turbo Automático");
        resposta.path("anuncio.preco").entity(String.class).isEqualTo("68900.00");
        resposta.path("anuncio.km").entity(Integer.class).isEqualTo(38000);
        resposta.path("anuncio.finalPlaca").entity(Integer.class).isEqualTo(7);
        resposta.path("anuncio.fotoCapa.url").entity(String.class)
                .isEqualTo("https://img.garagem.exemplo/an_7Hq2/1.jpg");
        resposta.path("anuncio.fotos").entityList(Object.class).hasSize(12);
    }

    @Test
    void paginacaoPorCursorPercorreTudoSemRepetir() {
        List<String> vistos = new ArrayList<>();
        String cursor = null;
        boolean continua = true;
        while (continua) {
            GraphQlTester.Response pagina = visitante.document("""
                    query($filtro: FiltroAnuncios, $after: String) { anuncios(filtro: $filtro, first: 7, after: $after) {
                        edges { node { id } } pageInfo { hasNextPage endCursor } totalCount } }""")
                    .variable("filtro", FILTRO).variable("after", cursor).execute();
            pagina.path("anuncios.totalCount").entity(Integer.class).isEqualTo(20);
            vistos.addAll(pagina.path("anuncios.edges[*].node.id").entityList(String.class).get());
            continua = pagina.path("anuncios.pageInfo.hasNextPage").entity(Boolean.class).get();
            cursor = pagina.path("anuncios.pageInfo.endCursor").entity(String.class).get();
        }
        assertThat(vistos).hasSize(20).doesNotHaveDuplicates();
    }

    @Test
    void anunciosDeVariosVendedoresEmUmaConsultaPorCampo() {
        List<Map<String, Object>> nove = java.util.stream.IntStream.rangeClosed(101, 109)
                .mapToObj(n -> Pedidos.representacao("Vendedor",
                        br.pucminas.garagem.plataforma.paginacao.Id.VENDEDOR.publicar(vendedor(n)))).toList();
        GraphQlTester.Response resposta = Pedidos.entidades(visitante, "Vendedor",
                "id anuncios(first: 2) { totalCount edges { node { titulo fotoCapa { url } } } }", nove);
        resposta.path("_entities[0].anuncios.edges").entityList(Object.class).hasSize(2);
        // ads, covers and totals
        assertThat(Pedidos.consultasSql(resposta)).isEqualTo(3);
    }

    @Test
    void entidadesSeguemAOrdemDoPedidoEmUmaConsulta() {
        GraphQlTester.Response resposta = Pedidos.entidades(visitante, "Anuncio", "id titulo codigoFipe", List.of(
                Pedidos.representacao("Anuncio", "an_7Hq4"), Pedidos.representacao("Anuncio", "an_naoexiste"),
                Pedidos.representacao("Anuncio", "an_7Hq2"), Pedidos.representacao("Anuncio", "an_7Hq4")));
        assertThat(resposta.path("_entities[0].id").entity(String.class).get()).isEqualTo("an_7Hq4");
        resposta.path("_entities[1]").valueIsNull();
        assertThat(resposta.path("_entities[2].codigoFipe").entity(String.class).get()).isEqualTo("015157-9");
        assertThat(Pedidos.consultasSql(resposta)).isEqualTo(1);
    }

    @Test
    void pausadoSoApareceParaODono() {
        String consulta = "{ anuncio(id: \"an_7HqT\") { status } }";
        visitante.document(consulta).execute().path("anuncio").valueIsNull();
        lojista(PAMPULHA).document(consulta).execute().path("anuncio.status").entity(String.class)
                .isEqualTo("PAUSADO");
    }

    @Test
    void textoDoFiltroNuncaViraSql() {
        visitante.document("query($f: FiltroAnuncios) { anuncios(filtro: $f) { totalCount } }")
                .variable("f", Map.of("cidade", "x' OR '1'='1")).execute()
                .path("anuncios.totalCount").entity(Integer.class).isEqualTo(0);
    }

    @Test
    void paginaEValorForaDoFormatoSaoRecusados() {
        visitante.document("{ anuncios(first: 101) { totalCount } }").execute().errors().satisfy(erros ->
                assertThat(erros).singleElement().satisfies(erro ->
                        assertThat(erro.getExtensions()).containsEntry("code", "BAD_USER_INPUT")));
        visitante.document("{ anuncios(filtro: {precoMaximo: 70000.0}) { totalCount } }").execute().errors()
                .satisfy(erros -> assertThat(erros).isNotEmpty());
    }

    @Test
    void aPlacaNaoExisteNoGrafo() {
        visitante.document("{ anuncio(id: \"an_7Hq2\") { placa } }").execute().errors()
                .satisfy(erros -> assertThat(erros).isNotEmpty());
    }
}
