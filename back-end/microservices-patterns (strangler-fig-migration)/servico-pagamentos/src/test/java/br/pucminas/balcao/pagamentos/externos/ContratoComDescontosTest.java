package br.pucminas.balcao.pagamentos.externos;

import au.com.dius.pact.consumer.MockServer;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.RequestResponsePact;
import au.com.dius.pact.core.model.annotations.Pact;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static au.com.dius.pact.consumer.dsl.LambdaDsl.newJsonBody;
import static org.assertj.core.api.Assertions.assertThat;

/** Section 13.5: the pending discount, asked again at the pickup. */
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(pactVersion = PactSpecVersion.V3)
class ContratoComDescontosTest {

    private static final String ARTERIS = "7891000100103";

    @Pact(provider = "descontos", consumer = "pagamentos")
    RequestResponsePact descontoPendente(PactDslWithProvider pacto) {
        return pacto.given("a cliente tem desconto no Arteris").uponReceiving("o desconto que ficou pendente")
                .method("GET").path("/descontos").query("cliente=referencia-cifrada&skus=" + ARTERIS)
                .willRespondWith().status(200).body(newJsonBody(corpo -> {
                    corpo.booleanValue("descontoPendente", false);
                    corpo.minArrayLike("descontos", 1, desconto -> {
                        desconto.stringType("sku", ARTERIS);
                        desconto.numberType("percentual", 35);
                    });
                }).build()).toPact();
    }

    @Test
    @PactTestFor(pactMethod = "descontoPendente")
    void consulta(MockServer servidor) {
        assertThat(new ConsultaDeDescontos(servidor.getUrl()).consultar("referencia-cifrada", List.of(ARTERIS)))
                .hasValueSatisfying(descontos -> assertThat(descontos.get(ARTERIS)).isEqualByComparingTo("35"));
    }
}
