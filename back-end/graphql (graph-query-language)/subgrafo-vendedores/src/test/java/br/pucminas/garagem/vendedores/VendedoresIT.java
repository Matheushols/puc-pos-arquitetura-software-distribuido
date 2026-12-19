package br.pucminas.garagem.vendedores;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.graphql.tester.AutoConfigureHttpGraphQlTester;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.graphql.test.tester.HttpGraphQlTester;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import br.pucminas.garagem.plataforma.paginacao.Id;
import br.pucminas.garagem.plataforma.teste.Pedidos;
import br.pucminas.garagem.plataforma.teste.PostgresDeTeste;

@SpringBootTest(properties = "garagem.contagem-na-resposta=true")
@AutoConfigureMockMvc
@AutoConfigureHttpGraphQlTester
class VendedoresIT {

    private static final UUID PAMPULHA = vendedor(101);

    @Autowired
    private HttpGraphQlTester visitante;
    @Autowired
    private JdbcClient jdbc;

    @DynamicPropertySource
    static void banco(DynamicPropertyRegistry propriedades) {
        PostgresDeTeste.registrar(propriedades);
    }

    /** T02: 20 representations of 9 sellers become one query with 9 keys. */
    @Test
    void vinteRepresentacoesDeNoveVendedoresEmUmaConsulta() {
        List<Map<String, Object>> vinte = IntStream.range(0, 20)
                .mapToObj(n -> representacao(101 + n % 9)).toList();
        GraphQlTester.Response resposta = Pedidos.entidades(visitante, "Vendedor", "nome", vinte);
        assertThat(resposta.path("_entities[*].nome").entityList(String.class).get()).hasSize(20)
                .startsWith("Auto Center Pampulha", "Savassi Veículos");
        assertThat(Pedidos.consultasSql(resposta)).isEqualTo(1);
    }

    @Test
    void reputacaoDeTodosEmMaisUmaConsulta() {
        GraphQlTester.Response resposta = Pedidos.entidades(visitante, "Vendedor",
                "nome tipo reputacao { nota totalAvaliacoes }", List.of(representacao(101), representacao(109)));
        resposta.path("_entities[0].reputacao.nota").entity(Double.class).isEqualTo(4.7);
        resposta.path("_entities[0].reputacao.totalAvaliacoes").entity(Integer.class).isEqualTo(212);
        resposta.path("_entities[1].reputacao.nota").valueIsNull();
        assertThat(Pedidos.consultasSql(resposta)).isEqualTo(2);
    }

    /** T11, inside the subgraph: the directive in the gateway is not the only protection. */
    @Test
    void telefoneSemLoginVemNuloEOrestoAparece() {
        Pedidos.entidades(visitante, "Vendedor", "nome telefone", List.of(representacao(101))).errors()
                .satisfy(erros -> assertThat(erros).singleElement().satisfies(erro -> {
                    assertThat(erro.getExtensions()).containsEntry("code", "UNAUTHENTICATED");
                    assertThat(erro.getPath()).isEqualTo("_entities[0].telefone");
                }))
                .path("_entities[0].nome").entity(String.class).isEqualTo("Auto Center Pampulha")
                .path("_entities[0].telefone").valueIsNull();
    }

    /** RN08. */
    @Test
    void cadaCompradorContaUmaVezComoContatoRevelado() {
        HttpGraphQlTester larissa = Pedidos.como(visitante, UUID.randomUUID(), "comprador", null);
        HttpGraphQlTester dono = Pedidos.como(visitante, UUID.randomUUID(), "lojista", PAMPULHA);
        int antes = contatos(dono);
        for (int vez = 0; vez < 2; vez++) {
            telefone(larissa).path("vendedor.telefone").entity(String.class).isEqualTo("(31) 3555-0101");
        }
        telefone(dono).path("vendedor.telefone").entity(String.class).isEqualTo("(31) 3555-0101");
        assertThat(contatos(dono)).isEqualTo(antes + 1);

        larissa.document("query($id: ID!) { vendedor(id: $id) { contatosRevelados } }")
                .variable("id", Id.VENDEDOR.publicar(PAMPULHA)).execute().errors().satisfy(erros ->
                        assertThat(erros.getFirst().getExtensions()).containsEntry("code", "FORBIDDEN"));
    }

    @Test
    void telefoneFicaCifradoNoBanco() {
        assertThat(jdbc.sql("SELECT telefone_cifrado FROM vendedor").query(String.class).list())
                .hasSize(11).noneMatch(telefone -> telefone.contains("5555") || telefone.contains("("));
    }

    private static GraphQlTester.Response telefone(HttpGraphQlTester quem) {
        return quem.document("query($id: ID!) { vendedor(id: $id) { telefone } }")
                .variable("id", Id.VENDEDOR.publicar(PAMPULHA)).execute();
    }

    private static int contatos(HttpGraphQlTester dono) {
        return dono.document("query($id: ID!) { vendedor(id: $id) { contatosRevelados } }")
                .variable("id", Id.VENDEDOR.publicar(PAMPULHA)).execute()
                .path("vendedor.contatosRevelados").entity(Integer.class).get();
    }

    private static Map<String, Object> representacao(int numero) {
        return Pedidos.representacao("Vendedor", Id.VENDEDOR.publicar(vendedor(numero)));
    }

    private static UUID vendedor(int numero) {
        return UUID.fromString("00000000-0000-4000-8000-000000000" + numero);
    }
}
