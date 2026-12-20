package br.pucminas.balcao.lojas.retirada;

import au.com.dius.pact.consumer.MockServer;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.RequestResponsePact;
import au.com.dius.pact.core.model.annotations.Pact;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static au.com.dius.pact.consumer.dsl.LambdaDsl.newJsonBody;
import static org.assertj.core.api.Assertions.assertThat;

/** Section 13.5: the value the customer hears at the counter. */
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(pactVersion = PactSpecVersion.V3)
class ContratoComPagamentosTest {

    private static final UUID PEDIDO = UUID.fromString("3f0c1d52-6a53-4c0e-9d0f-5a1b7c2e8f10");

    @Pact(provider = "pagamentos", consumer = "lojas")
    RequestResponsePact previa(PactDslWithProvider pacto) {
        return pacto.given("um pedido autorizado com desconto pendente").uponReceiving("a prévia do valor no balcão")
                .method("GET").path("/pagamentos/" + PEDIDO + "/previa").query("semReceita=7891000100103")
                .matchHeader("Authorization", "Bearer .+", "Bearer token-da-fernanda")
                .willRespondWith().status(200).body(newJsonBody(corpo -> {
                    corpo.numberType("valor", new BigDecimal("49.9"));
                    corpo.booleanValue("descontoPendente", true);
                }).build()).toPact();
    }

    @Test
    @PactTestFor(pactMethod = "previa")
    void consulta(MockServer servidor) {
        assertThat(new ConsultaDePagamento(servidor.getUrl())
                .previa(PEDIDO, List.of("7891000100103"), "token-da-fernanda"))
                .hasValueSatisfying(previa -> assertThat(previa.valor()).isEqualByComparingTo("49.90"));
    }
}
