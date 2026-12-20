package br.pucminas.balcao.descontos

import au.com.dius.pact.provider.junit5.HttpTestTarget
import au.com.dius.pact.provider.junit5.PactVerificationContext
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider
import au.com.dius.pact.provider.junitsupport.IgnoreNoPactsToVerify
import au.com.dius.pact.provider.junitsupport.Provider
import au.com.dius.pact.provider.junitsupport.State
import au.com.dius.pact.provider.junitsupport.loader.PactFolder
import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.WireMock.any
import com.github.tomakehurst.wiremock.client.WireMock.anyUrl
import com.github.tomakehurst.wiremock.client.WireMock.okJson
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.options
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.TestTemplate
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith

/** T21: an answer with "percentual" renamed, as a careless change here would make it, does not pass the contracts. */
@Provider("descontos")
@PactFolder("../contratos/pacts")
class CampoRenomeadoTest {
    private val renomeado = WireMockServer(options().dynamicPort())

    @BeforeEach
    fun alvo(contexto: PactVerificationContext) {
        renomeado.start()
        renomeado.stubFor(
            any(anyUrl()).willReturn(
                okJson("""{"descontos":[{"sku":"7891000100103","porcentagem":35}],"descontoPendente":false}"""),
            ),
        )
        contexto.target = HttpTestTarget("localhost", renomeado.port())
    }

    @AfterEach
    fun parar() = renomeado.stop()

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider::class)
    fun `T21 campo renomeado reprova o contrato`(contexto: PactVerificationContext) {
        val erro = assertThrows<AssertionError> { contexto.verifyInteraction() }
        check("percentual" in erro.message.orEmpty()) { erro.message.orEmpty() }
    }

    @State("a cliente tem desconto no Arteris")
    fun descontoNoArteris() = Unit
}
