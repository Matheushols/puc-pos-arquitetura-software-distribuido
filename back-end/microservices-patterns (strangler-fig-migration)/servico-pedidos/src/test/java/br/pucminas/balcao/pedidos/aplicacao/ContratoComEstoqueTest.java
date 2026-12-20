package br.pucminas.balcao.pedidos.aplicacao;

import au.com.dius.pact.consumer.MockServer;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.RequestResponsePact;
import au.com.dius.pact.core.model.annotations.Pact;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static au.com.dius.pact.consumer.dsl.LambdaDsl.newJsonBody;
import static org.assertj.core.api.Assertions.assertThat;

/** Section 13.5: the courtesy check before an order is created. */
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(pactVersion = PactSpecVersion.V3)
class ContratoComEstoqueTest {

    private static final String ARTERIS = "7891000100103";

    @Pact(provider = "estoque", consumer = "pedidos")
    RequestResponsePact naLoja(PactDslWithProvider pacto) {
        return pacto.given("a loja 12 tem Arteris").uponReceiving("o disponível em volta de uma loja")
                .method("GET").path("/api/disponibilidade/" + ARTERIS).query("lojaId=12")
                .willRespondWith().status(200).body(newJsonBody(corpo -> {
                    corpo.booleanValue("consulteALoja", false);
                    corpo.minArrayLike("lojas", 1, loja -> {
                        loja.integerType("lojaId", 12);
                        loja.integerType("disponivel", 6);
                    });
                }).build()).toPact();
    }

    @Test
    @PactTestFor(pactMethod = "naLoja")
    void consulta(MockServer servidor) {
        ConsultaDeEstoque estoque = new ConsultaDeEstoque(servidor.getUrl());
        assertThat(estoque.lojasProximasSeFaltar(ARTERIS, 12, 6)).isEmpty();
    }
}
