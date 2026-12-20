package br.pucminas.balcao.pedidos.eventos;

import au.com.dius.pact.provider.PactVerifyProvider;
import au.com.dius.pact.provider.junit5.MessageTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import br.pucminas.balcao.pedidos.aplicacao.Pedidos.Cliente;
import br.pucminas.balcao.pedidos.dominio.ClasseDispensacao;
import br.pucminas.balcao.pedidos.dominio.ItemPedido;
import br.pucminas.balcao.pedidos.dominio.Pedido;
import br.pucminas.balcao.pedidos.eventos.Publicados.CancelamentoSolicitado;
import br.pucminas.balcao.pedidos.eventos.Publicados.PedidoCriado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static br.pucminas.balcao.pedidos.eventos.EventosDeContrato.PEDIDO;
import static br.pucminas.balcao.pedidos.eventos.EventosDeContrato.publicado;

/** Section 13.5: what the consumers expect, against what the outbox of this service really writes. */
@Provider("pedidos-eventos")
@PactFolder("../contratos/pacts")
public class ContratosDosEventosPublicadosTest {

    @BeforeEach
    void alvo(PactVerificationContext contexto) {
        contexto.setTarget(new MessageTestTarget(List.of(getClass().getPackageName())));
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void verificar(PactVerificationContext contexto) {
        contexto.verifyInteraction();
    }

    @PactVerifyProvider("um pedido criado")
    public String criado() {
        ItemPedido arteris = ItemPedido.comPercentual("7891000100103", "Arteris 50 mg", 1, new BigDecimal("89.90"),
                BigDecimal.ZERO, ClasseDispensacao.RECEITA_SIMPLES);
        UUID juliana = UUID.randomUUID();
        Pedido pedido = Pedido.novo(juliana, 12, List.of(arteris), true, Instant.now());
        return publicado(PedidoCriado.de(pedido,
                new Cliente(juliana, "Juliana Nogueira", "referencia-cifrada", "tok_ok", "João Nogueira")));
    }

    @PactVerifyProvider("um cancelamento solicitado")
    public String cancelamento() {
        return publicado(new CancelamentoSolicitado(PEDIDO, 12));
    }
}
