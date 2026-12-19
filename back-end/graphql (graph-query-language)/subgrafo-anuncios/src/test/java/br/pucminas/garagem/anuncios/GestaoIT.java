package br.pucminas.garagem.anuncios;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.graphql.test.tester.HttpGraphQlTester;
import org.springframework.jdbc.core.simple.JdbcClient;

class GestaoIT extends TesteDeAnuncios {

    private static final String PUBLICAR = """
            mutation($input: PublicarAnuncioInput!) { publicarAnuncio(input: $input) {
                anuncio { id status finalPlaca visualizacoes } erros { codigo campo } } }""";

    @Autowired
    private JdbcClient jdbc;

    /** T10. */
    @Test
    void particularNaoPublicaOTerceiro() {
        publicar(particular(RENATO), 3).path("publicarAnuncio.erros[0].codigo").entity(String.class)
                .isEqualTo("LIMITE_DE_ANUNCIOS");
    }

    @Test
    void duasPublicacoesAoMesmoTempoNaoFuramOLimite() {
        HttpGraphQlTester diego = particular(DIEGO);
        // Diego has 1 active ad: of 6 simultaneous requests, only one fits
        List<CompletableFuture<Integer>> pedidos = IntStream.range(0, 6)
                .mapToObj(n -> CompletableFuture.supplyAsync(() -> publicar(diego, 3)
                        .path("publicarAnuncio.erros").entityList(Object.class).get().size()))
                .toList();
        assertThat(pedidos.stream().map(CompletableFuture::join).filter(erros -> erros == 0)).hasSize(1);
    }

    @Test
    void semFotosSuficientesFicaRascunhoEPublicaAoCompletar() {
        HttpGraphQlTester dono = lojista(UUID.randomUUID());
        GraphQlTester.Response rascunho = publicar(dono, 2);
        rascunho.path("publicarAnuncio.anuncio.status").entity(String.class).isEqualTo("RASCUNHO");
        rascunho.path("publicarAnuncio.anuncio.finalPlaca").entity(Integer.class).isEqualTo(3);
        rascunho.path("publicarAnuncio.erros[0].codigo").entity(String.class).isEqualTo("FOTOS_INSUFICIENTES");
        String id = rascunho.path("publicarAnuncio.anuncio.id").entity(String.class).get();

        GraphQlTester.Response completo = dono.document("""
                mutation($input: AdicionarFotosInput!) { adicionarFotos(input: $input) {
                    anuncio { status fotos { ordem } } erros { codigo } } }""")
                .variable("input", Map.of("anuncioId", id, "fotos", fotos(1))).execute();
        completo.path("adicionarFotos.erros").entityList(Object.class).hasSize(0);
        completo.path("adicionarFotos.anuncio.status").entity(String.class).isEqualTo("ATIVO");
        completo.path("adicionarFotos.anuncio.fotos[*].ordem").entityList(Integer.class).containsExactly(1, 2, 3);
    }

    @Test
    void precoNovoVaiParaOHistoricoEParaOOutboxNaMesmaTransacao() {
        HttpGraphQlTester dono = lojista(UUID.randomUUID());
        String id = publicar(dono, 3).path("publicarAnuncio.anuncio.id").entity(String.class).get();

        GraphQlTester.Response alterado = alterarPreco(dono, id, "45000.00");
        alterado.path("alterarPreco.anuncio.preco").entity(String.class).isEqualTo("45000.00");
        alterado.path("alterarPreco.anuncio.historicoPrecos[0].precoAnterior").entity(String.class)
                .isEqualTo("50000.00");
        assertThat(jdbc.sql("SELECT dados->>'precoAnterior' FROM outbox WHERE tipo = 'PRECO_ALTERADO' ORDER BY id DESC")
                .query(String.class).list().getFirst()).isEqualTo("50000.00");

        alterarPreco(dono, id, "4999.99").path("alterarPreco.erros[0].codigo").entity(String.class)
                .isEqualTo("PRECO_FORA_DA_FAIXA");
        alterarPreco(lojista(PAMPULHA), id, "46000.00").path("alterarPreco.erros[0].codigo").entity(String.class)
                .isEqualTo("NAO_E_DONO");
    }

    @Test
    void suspensoSoVoltaPeloModerador() {
        HttpGraphQlTester dono = lojista(UUID.randomUUID());
        String id = publicar(dono, 3).path("publicarAnuncio.anuncio.id").entity(String.class).get();

        mudar(moderador(), "suspenderAnuncio", id).path("suspenderAnuncio.anuncio.status").entity(String.class)
                .isEqualTo("SUSPENSO");
        mudar(dono, "reativarAnuncio", id).path("reativarAnuncio.erros[0].codigo").entity(String.class)
                .isEqualTo("TRANSICAO_INVALIDA");
        mudar(dono, "liberarAnuncio", id).errors().satisfy(erros ->
                assertThat(erros.getFirst().getExtensions()).containsEntry("code", "FORBIDDEN"));
        mudar(moderador(), "liberarAnuncio", id).path("liberarAnuncio.anuncio.status").entity(String.class)
                .isEqualTo("ATIVO");
        mudar(dono, "marcarVendido", id).path("marcarVendido.anuncio.status").entity(String.class)
                .isEqualTo("VENDIDO");
        mudar(dono, "reativarAnuncio", id).path("reativarAnuncio.erros[0].codigo").entity(String.class)
                .isEqualTo("TRANSICAO_INVALIDA");
    }

    @Test
    void visitasContamParaODonoEmaisNinguemVe() {
        HttpGraphQlTester dono = lojista(UUID.randomUUID());
        String id = publicar(dono, 3).path("publicarAnuncio.anuncio.id").entity(String.class).get();
        String pagina = "query($id: ID!) { anuncio(id: $id) { titulo visualizacoes } }";

        visitante.document(pagina).variable("id", id).execute().errors().satisfy(erros ->
                assertThat(erros.getFirst().getExtensions()).containsEntry("code", "UNAUTHENTICATED"));
        lojista(PAMPULHA).document(pagina).variable("id", id).execute().errors().satisfy(erros ->
                assertThat(erros.getFirst().getExtensions()).containsEntry("code", "FORBIDDEN"));
        dono.document(pagina).variable("id", id).execute().path("anuncio.visualizacoes").entity(Integer.class)
                .isEqualTo(2);
    }

    @Test
    void semLoginNaoHaMutacao() {
        publicar(visitante, 3).errors().satisfy(erros ->
                assertThat(erros.getFirst().getExtensions()).containsEntry("code", "UNAUTHENTICATED"));
    }

    @Test
    void placaFicaCifradaNoBanco() {
        assertThat(jdbc.sql("SELECT placa_cifrada FROM anuncio").query(String.class).list())
                .noneMatch(placa -> placa.matches("[A-Z]{3}\\d[A-Z0-9]\\d{2}"));
    }

    private static GraphQlTester.Response publicar(HttpGraphQlTester quem, int quantasFotos) {
        Map<String, Object> input = new HashMap<>(Map.of("titulo", "Fiat Uno 1.0", "marca", "Fiat", "modelo", "Uno",
                "codigoFipe", "001004-9", "preco", "50000.00", "ano", 2020, "quilometragem", 70000,
                "cambio", "MANUAL", "cidade", "Ouro Preto"));
        input.put("placa", "abc-1d23");
        input.put("fotos", fotos(quantasFotos));
        return quem.document(PUBLICAR).variable("input", input).execute();
    }

    private static GraphQlTester.Response alterarPreco(HttpGraphQlTester quem, String id, String preco) {
        return quem.document("""
                mutation($input: AlterarPrecoInput!) { alterarPreco(input: $input) {
                    anuncio { preco historicoPrecos { precoAnterior precoNovo } } erros { codigo } } }""")
                .variable("input", Map.of("anuncioId", id, "novoPreco", preco)).execute();
    }

    private static GraphQlTester.Response mudar(HttpGraphQlTester quem, String mutacao, String id) {
        return quem.document("mutation($input: MudarStatusInput!) { " + mutacao
                + "(input: $input) { anuncio { status } erros { codigo } } }")
                .variable("input", Map.of("anuncioId", id)).execute();
    }

    private static List<String> fotos(int quantas) {
        return Collections.nCopies(quantas, "https://img.garagem.exemplo/uno.jpg");
    }
}
