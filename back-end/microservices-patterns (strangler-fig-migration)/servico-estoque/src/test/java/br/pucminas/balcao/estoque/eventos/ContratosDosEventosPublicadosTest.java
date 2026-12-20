package br.pucminas.balcao.estoque.eventos;

import au.com.dius.pact.provider.PactVerifyProvider;
import au.com.dius.pact.provider.junit5.MessageTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import br.pucminas.balcao.estoque.eventos.Publicados.EstoqueReservado;
import br.pucminas.balcao.estoque.eventos.Publicados.ReservaEmRisco;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static br.pucminas.balcao.estoque.eventos.EventosDeContrato.PEDIDO;
import static br.pucminas.balcao.estoque.eventos.EventosDeContrato.publicado;

/** Section 13.5: what the consumers expect, against what the outbox of this service really writes. */
@Provider("estoque-eventos")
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

    @PactVerifyProvider("um estoque reservado")
    public String reservado() {
        return publicado(new EstoqueReservado(PEDIDO, 12));
    }

    @PactVerifyProvider("uma reserva em risco")
    public String emRisco() {
        return publicado(new ReservaEmRisco(PEDIDO, 12, "7891000100103", 0));
    }
}
