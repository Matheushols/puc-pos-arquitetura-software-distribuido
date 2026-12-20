package br.pucminas.balcao.pagamentos.eventos;

import au.com.dius.pact.provider.PactVerifyProvider;
import au.com.dius.pact.provider.junit5.MessageTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import br.pucminas.balcao.pagamentos.eventos.Publicados.PagamentoCapturado;
import br.pucminas.balcao.pagamentos.eventos.Publicados.PagamentoEstornado;
import br.pucminas.balcao.pagamentos.eventos.Publicados.PagamentoPreAutorizado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

import java.math.BigDecimal;
import java.util.List;

import static br.pucminas.balcao.pagamentos.eventos.EventosDeContrato.PEDIDO;
import static br.pucminas.balcao.pagamentos.eventos.EventosDeContrato.publicado;

/** Section 13.5: what the consumers expect, against what the outbox of this service really writes. */
@Provider("pagamentos-eventos")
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

    @PactVerifyProvider("um pagamento pré-autorizado")
    public String preAutorizado() {
        return publicado(new PagamentoPreAutorizado(PEDIDO, new BigDecimal("139.80")));
    }

    @PactVerifyProvider("um pagamento capturado")
    public String capturado() {
        return publicado(new PagamentoCapturado(PEDIDO, new BigDecimal("108.34"), new BigDecimal("31.46"), false, null));
    }

    @PactVerifyProvider("um pagamento estornado")
    public String estornado() {
        return publicado(new PagamentoEstornado(PEDIDO, new BigDecimal("108.34")));
    }
}
