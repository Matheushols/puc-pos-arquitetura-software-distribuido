package br.pucminas.balcao.pedidos;

import au.com.dius.pact.provider.junit5.HttpTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import br.pucminas.balcao.pedidos.aplicacao.RepositorioDePedidos;
import br.pucminas.balcao.pedidos.dominio.ClasseDispensacao;
import br.pucminas.balcao.pedidos.dominio.ItemPedido;
import br.pucminas.balcao.pedidos.dominio.Pedido;
import br.pucminas.balcao.pedidos.dominio.StatusPedido;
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
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

/** Section 13.5: the contracts of the BFF against the real API of this service. */
@Provider("pedidos")
@PactFolder("../contratos/pacts")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"spring.kafka.listener.auto-startup=false", "balcao.estoque-url=http://localhost:1"})
class ContratoHttpIT extends Infra {

    private static final UUID JULIANA = UUID.randomUUID();
    private static final UUID PEDIDO = UUID.fromString("3f0c1d52-6a53-4c0e-9d0f-5a1b7c2e8f10");

    @MockitoBean
    JwtDecoder tokens;
    @Autowired
    RepositorioDePedidos repositorio;
    @LocalServerPort
    int porta;

    @BeforeEach
    void alvo(PactVerificationContext contexto) {
        contexto.setTarget(new HttpTestTarget("localhost", porta));
        given(tokens.decode(anyString())).willReturn(Jwt.withTokenValue("token").header("alg", "RS256")
                .subject(JULIANA.toString()).claim("nome", "Juliana Nogueira").claim("papel", "CLIENTE")
                .claim("cpf_ref", "cifrado").build());
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void verificar(PactVerificationContext contexto) {
        contexto.verifyInteraction();
    }

    @State("a Juliana tem um pedido confirmado")
    void pedidoConfirmado() {
        if (repositorio.buscar(PEDIDO).isEmpty()) {
            ItemPedido arteris = new ItemPedido("7891000100103", "Arteris 50 mg", 1, new BigDecimal("89.90"),
                    BigDecimal.ZERO, ClasseDispensacao.RECEITA_SIMPLES);
            repositorio.inserir(new Pedido(PEDIDO, "K7M-42", JULIANA, 12, List.of(arteris), false,
                    StatusPedido.CONFIRMADO, null, Instant.now(), null), null);
        }
    }
}
