package br.pucminas.balcao.pagamentos;

import au.com.dius.pact.provider.junit5.HttpTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import br.pucminas.balcao.pagamentos.aplicacao.RepositorioDePagamentos;
import br.pucminas.balcao.pagamentos.dominio.Pagamento;
import br.pucminas.balcao.pagamentos.dominio.StatusPagamento;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

/** Section 13.5: the contract of Lojas against the real API of this service. */
@Provider("pagamentos")
@PactFolder("../contratos/pacts")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"spring.kafka.listener.auto-startup=false", "balcao.descontos-url=http://localhost:1"})
class ContratoHttpIT extends Infra {

    private static final UUID PEDIDO = UUID.fromString("3f0c1d52-6a53-4c0e-9d0f-5a1b7c2e8f10");

    @MockitoBean
    JwtDecoder tokens;
    @Autowired
    RepositorioDePagamentos repositorio;
    @LocalServerPort
    int porta;

    @BeforeEach
    void alvo(PactVerificationContext contexto) {
        contexto.setTarget(new HttpTestTarget("localhost", porta));
        given(tokens.decode(anyString())).willReturn(Jwt.withTokenValue("token").header("alg", "RS256")
                .subject("fernanda").claim("papel", "FARMACEUTICO").claim("loja_id", 12).build());
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void verificar(PactVerificationContext contexto) {
        contexto.verifyInteraction();
    }

    @State("um pedido autorizado com desconto pendente")
    void autorizado() {
        if (repositorio.buscar(PEDIDO).isEmpty()) {
            repositorio.inserir(new Pagamento(PEDIDO, "tok_ok", "referencia-cifrada", true, false, null, BigDecimal.ZERO,
                    BigDecimal.ZERO, StatusPagamento.PENDENTE,
                    List.of(new Pagamento.Item("7891000100202", 1, new BigDecimal("49.90"), BigDecimal.ZERO))));
            repositorio.autorizar(PEDIDO, "tx_contrato", new BigDecimal("49.90"));
        }
    }
}
