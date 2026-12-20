package br.pucminas.balcao.estoque.consulta;

import au.com.dius.pact.consumer.MockServer;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.RequestResponsePact;
import au.com.dius.pact.core.model.annotations.Pact;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;

import static au.com.dius.pact.consumer.dsl.LambdaDsl.newJsonArrayMinLike;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** Section 13.5: the fields of the stores that Estoque copies. */
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(pactVersion = PactSpecVersion.V3)
class ContratoComLojasTest {

    @Pact(provider = "lojas", consumer = "estoque")
    RequestResponsePact diretorio(PactDslWithProvider pacto) {
        return pacto.uponReceiving("o cadastro de lojas para a cópia do Estoque").method("GET").path("/api/lojas")
                .willRespondWith().status(200).body(newJsonArrayMinLike(1, lista -> lista.object(loja -> {
                    loja.integerType("id", 12);
                    loja.stringType("nome", "Balcão Aldeota");
                    loja.numberType("latitude", new BigDecimal("-3.739074"));
                    loja.numberType("longitude", new BigDecimal("-38.491349"));
                })).build()).toPact();
    }

    @Test
    @PactTestFor(pactMethod = "diretorio")
    void copiaAsLojas(MockServer servidor) {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        new DiretorioDeLojas(jdbc, servidor.getUrl()).copiar();
        verify(jdbc).update(contains("INSERT INTO loja"), eq(12), eq("Balcão Aldeota"), eq(-3.739074), eq(-38.491349));
    }
}
