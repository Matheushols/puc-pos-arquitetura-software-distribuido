package br.pucminas.garagem.interacoes;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.graphql.test.tester.HttpGraphQlTester;

import br.pucminas.garagem.plataforma.paginacao.Id;
import br.pucminas.garagem.plataforma.teste.Pedidos;

class FavoritosEPerguntasIT extends TesteDeInteracoes {

    private static final String HB20 = "an_7Hq2";

    @Test
    void favoritarDuasVezesContaUma() {
        String anuncio = anunciar("68900.00");
        UUID usuario = UUID.randomUUID();
        HttpGraphQlTester larissa = comprador(usuario);
        String favoritar = "mutation($id: ID!) { favoritar(anuncioId: $id) { anuncio { favoritado totalFavoritos } } }";
        larissa.document(favoritar).variable("id", anuncio).execute();
        GraphQlTester.Response segunda = larissa.document(favoritar).variable("id", anuncio).execute();
        segunda.path("favoritar.anuncio.favoritado").entity(Boolean.class).isEqualTo(true);
        segunda.path("favoritar.anuncio.totalFavoritos").entity(Integer.class).isEqualTo(1);
        assertThat(jdbc.sql("SELECT preco_quando_favoritou::text FROM favorito WHERE comprador_id = :c")
                .param("c", usuario).query(String.class).single()).isEqualTo("68900.00");

        larissa.document("{ meusFavoritos { totalCount edges { node { id } } } }").execute()
                .path("meusFavoritos.edges[0].node.id").entity(String.class).isEqualTo(anuncio);
        larissa.document("mutation($id: ID!) { desfavoritar(anuncioId: $id) { anuncio { favoritado } } }")
                .variable("id", anuncio).execute().path("desfavoritar.anuncio.favoritado").entity(Boolean.class)
                .isEqualTo(false);
    }

    /** One query per field, whatever the number of ads. */
    @Test
    void vinteAnunciosUmaConsultaPorCampo() {
        List<Map<String, Object>> vinte = IntStream.range(0, 20).mapToObj(n -> Pedidos.representacao("Anuncio",
                n == 0 ? HB20 : Id.ANUNCIO.publicar(UUID.randomUUID()))).toList();
        GraphQlTester.Response resposta = Pedidos.entidades(comprador(UUID.randomUUID()), "Anuncio",
                "totalFavoritos favoritado perguntas(first: 2) { totalCount pageInfo { hasNextPage } "
                        + "edges { node { texto resposta } } }", vinte);
        resposta.path("_entities[0].totalFavoritos").entity(Integer.class).isEqualTo(36);
        resposta.path("_entities[0].perguntas.totalCount").entity(Integer.class).isEqualTo(3);
        resposta.path("_entities[0].perguntas.pageInfo.hasNextPage").entity(Boolean.class).isEqualTo(true);
        resposta.path("_entities[0].perguntas.edges[0].node.texto").entity(String.class)
                .isEqualTo("Os pneus são novos?");
        resposta.path("_entities[19].perguntas.edges").entityList(Object.class).hasSize(0);
        assertThat(Pedidos.consultasSql(resposta)).isEqualTo(4);
    }

    @Test
    void perguntaModeradaERespondidaPeloDonoUmaVez() {
        String anuncio = anunciar("68900.00");
        HttpGraphQlTester larissa = comprador(UUID.randomUUID());
        perguntar(larissa, anuncio, "Me chama no 31 99999-0000").path("perguntar.erros[0].codigo")
                .entity(String.class).isEqualTo("TEXTO_NAO_PERMITIDO");
        String pergunta = perguntar(larissa, anuncio, "Tem chave reserva?").path("perguntar.pergunta.id")
                .entity(String.class).get();

        responder(dono(UUID.randomUUID()), pergunta).path("responderPergunta.erros[0].codigo").entity(String.class)
                .isEqualTo("NAO_E_DONO");
        responder(dono(LOJA), pergunta).path("responderPergunta.pergunta.resposta").entity(String.class)
                .isEqualTo("Sim, tem.");
        responder(dono(LOJA), pergunta).path("responderPergunta.erros[0].codigo").entity(String.class)
                .isEqualTo("PERGUNTA_JA_RESPONDIDA");
    }

    @Test
    void visitanteVePerguntasMasNaoOFavoritado() {
        Pedidos.entidades(visitante(), "Anuncio", "favoritado totalFavoritos",
                List.of(Pedidos.representacao("Anuncio", HB20))).errors()
                .satisfy(erros -> assertThat(erros).singleElement().satisfies(erro ->
                        assertThat(erro.getExtensions()).containsEntry("code", "UNAUTHENTICATED")))
                .path("_entities[0].totalFavoritos").entity(Integer.class).isEqualTo(36);
    }

    private static GraphQlTester.Response perguntar(HttpGraphQlTester quem, String anuncio, String texto) {
        return quem.document("mutation($input: PerguntarInput!) { perguntar(input: $input) { pergunta { id } "
                + "erros { codigo } } }").variable("input", Map.of("anuncioId", anuncio, "texto", texto)).execute();
    }

    private static GraphQlTester.Response responder(HttpGraphQlTester quem, String pergunta) {
        return quem.document("mutation($input: ResponderPerguntaInput!) { responderPergunta(input: $input) { "
                + "pergunta { resposta } erros { codigo } } }")
                .variable("input", Map.of("perguntaId", pergunta, "resposta", "Sim, tem.")).execute();
    }
}
