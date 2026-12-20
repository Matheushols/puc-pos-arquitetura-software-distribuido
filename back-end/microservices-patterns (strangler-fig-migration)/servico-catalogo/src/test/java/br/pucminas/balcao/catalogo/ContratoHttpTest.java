package br.pucminas.balcao.catalogo;

import au.com.dius.pact.provider.junit5.HttpTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import br.pucminas.balcao.catalogo.busca.ClasseDispensacao;
import br.pucminas.balcao.catalogo.busca.IndiceDeProdutos;
import br.pucminas.balcao.catalogo.busca.Produto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.BDDMockito.given;

/** Section 13.5: the contracts of the consumers against the real API of this service. */
@Provider("catalogo")
@PactFolder("../contratos/pacts")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.kafka.listener.auto-startup=false")
class ContratoHttpTest {

    private static final String ARTERIS = "7891000100103";

    @MockitoBean
    IndiceDeProdutos indice;
    @LocalServerPort
    int porta;

    @BeforeEach
    void alvo(PactVerificationContext contexto) {
        contexto.setTarget(new HttpTestTarget("localhost", porta));
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void verificar(PactVerificationContext contexto) {
        contexto.verifyInteraction();
    }

    @State("o Arteris está no catálogo")
    void arteris() {
        given(indice.porSku(List.of(ARTERIS))).willReturn(List.of(new Produto(ARTERIS, "Arteris 50 mg, 30 comprimidos",
                "Losartana Potássica", "Arteris", ClasseDispensacao.RECEITA_SIMPLES, new BigDecimal("89.90"))));
    }
}
