package br.pucminas.balcao.lojas.eventos;

import au.com.dius.pact.provider.PactVerifyProvider;
import au.com.dius.pact.provider.junit5.MessageTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import br.pucminas.balcao.lojas.eventos.Publicados.ItemSemProduto;
import br.pucminas.balcao.lojas.eventos.Publicados.PedidoCancelado;
import br.pucminas.balcao.lojas.eventos.Publicados.PedidoEmSeparacao;
import br.pucminas.balcao.lojas.eventos.Publicados.PedidoProntoParaRetirada;
import br.pucminas.balcao.lojas.eventos.Publicados.PedidoRetirado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

import java.time.Instant;
import java.util.List;

import static br.pucminas.balcao.lojas.eventos.EventosDeContrato.PEDIDO;
import static br.pucminas.balcao.lojas.eventos.EventosDeContrato.publicado;

/** Section 13.5: what the consumers expect, against what the outbox of this service really writes. */
@Provider("lojas-eventos")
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

    @PactVerifyProvider("um pedido em separação")
    public String emSeparacao() {
        return publicado(new PedidoEmSeparacao(PEDIDO, 12, Instant.now()));
    }

    @PactVerifyProvider("um pedido pronto")
    public String pronto() {
        return publicado(new PedidoProntoParaRetirada(PEDIDO, 12, Instant.now()));
    }

    @PactVerifyProvider("um item sem produto")
    public String semProduto() {
        return publicado(new ItemSemProduto(PEDIDO, 12, "7891000100202"));
    }

    @PactVerifyProvider("um pedido retirado")
    public String retirado() {
        return publicado(new PedidoRetirado(PEDIDO, 12, List.of(new PedidoRetirado.Item("7891000100103", 1)),
                List.of(), false, null, Instant.now()));
    }

    @PactVerifyProvider("um pedido cancelado")
    public String cancelado() {
        return publicado(new PedidoCancelado(PEDIDO, 12, "a seu pedido"));
    }
}
