package br.pucminas.balcao.descontos

import au.com.dius.pact.provider.junit5.HttpTestTarget
import au.com.dius.pact.provider.junit5.PactVerificationContext
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider
import au.com.dius.pact.provider.junitsupport.Provider
import au.com.dius.pact.provider.junitsupport.State
import au.com.dius.pact.provider.junitsupport.loader.PactFolder
import br.pucminas.balcao.descontos.elegibilidade.Consulta
import br.pucminas.balcao.descontos.elegibilidade.Desconto
import br.pucminas.balcao.descontos.elegibilidade.Descontos
import br.pucminas.balcao.descontos.elegibilidade.Origem
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.TestTemplate
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.BDDMockito.given
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import java.math.BigDecimal

private const val ARTERIS = "7891000100103"

/** Section 13.5: the contracts of the BFF and of Pagamentos against the real API of this service. */
@Provider("descontos")
@PactFolder("../contratos/pacts")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ContratoHttpIT {
    @MockitoBean
    lateinit var descontos: Descontos

    @LocalServerPort
    var porta = 0

    @BeforeEach
    fun alvo(contexto: PactVerificationContext) {
        contexto.target = HttpTestTarget("localhost", porta)
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider::class)
    fun verificar(contexto: PactVerificationContext) = contexto.verifyInteraction()

    @State("a cliente tem desconto no Arteris")
    fun descontoNoArteris() {
        given(descontos.consultar("referencia-cifrada", listOf(ARTERIS)))
            .willReturn(Consulta(listOf(Desconto(ARTERIS, BigDecimal(35), Origem.PBM)), descontoPendente = false))
    }

    companion object {
        @JvmStatic
        @DynamicPropertySource
        fun infra(registro: DynamicPropertyRegistry) = DescontosIT.infra(registro)
    }
}
