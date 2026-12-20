package br.pucminas.balcao.descontos.pbm

import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.WireMock.okJson
import com.github.tomakehurst.wiremock.client.WireMock.post
import com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.serverError
import com.github.tomakehurst.wiremock.client.WireMock.aResponse
import com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.options
import com.github.tomakehurst.wiremock.http.Fault
import com.github.tomakehurst.wiremock.stubbing.Scenario
import io.github.resilience4j.circuitbreaker.CircuitBreaker.State
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.comparables.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import java.math.BigDecimal
import java.time.Duration
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.time.measureTime

private const val ARTERIS = "7891000100103"
private const val CPF = "52998224725"
private const val DESCONTO_35 = """{"descontos":[{"sku":"$ARTERIS","percentual":35}]}"""

class PbmProtegidoTest : FunSpec({

    val servidor = WireMockServer(options().dynamicPort().containerThreads(60))
    beforeSpec { servidor.start() }
    afterSpec { servidor.stop() }
    beforeTest { servidor.resetAll() }

    fun pbm(tempoLimite: Duration = Duration.ofMillis(300), tempoAberto: Duration = Duration.ofMillis(400)): PbmProtegido {
        val propriedades = PbmProperties(
            url = servidor.baseUrl(), tempoLimite = tempoLimite, tempoAberto = tempoAberto,
            esperaDaNovaTentativa = Duration.ofMillis(20),
        )
        return PbmProtegido(ClienteDoPbm(propriedades), propriedades, SimpleMeterRegistry())
    }

    fun responder(resposta: com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder) =
        servidor.stubFor(post("/elegibilidades").willReturn(resposta))

    fun chamadas() = servidor.findAll(postRequestedFor(urlEqualTo("/elegibilidades"))).size

    fun PbmProtegido.consultar() = consultar(CPF, listOf(ARTERIS))

    test("T08: 12 de 20 chamadas com falha abrem o circuito") {
        val pbm = pbm()
        responder(okJson(DESCONTO_35))
        repeat(8) { pbm.consultar() }
        responder(serverError())
        repeat(11) { pbm.consultar() }
        pbm.estado shouldBe State.CLOSED
        pbm.consultar()
        pbm.estado shouldBe State.OPEN
    }

    test("T09: com o circuito aberto, o plano B responde sem chamar o PBM") {
        val pbm = pbm(tempoAberto = Duration.ofMinutes(1))
        responder(serverError())
        repeat(20) { pbm.consultar() }
        chamadas() shouldBe 20

        val tempo = measureTime { repeat(100) { pbm.consultar() shouldBe RespostaDoPbm.Indisponivel } }
        chamadas() shouldBe 20
        tempo.inWholeMilliseconds / 100 shouldBeLessThan 50
    }

    test("T10: de 25 chamadas simultâneas, 20 esperam o PBM e 5 recebem o plano B na hora") {
        val pbm = pbm(tempoLimite = Duration.ofSeconds(5))
        responder(okJson(DESCONTO_35).withFixedDelay(1_000))
        Executors.newVirtualThreadPerTaskExecutor().use { executor ->
            val respostas = executor.invokeAll(List(25) { Callable { pbm.consultar() } }).map { it.get() }
            respostas.filterIsInstance<RespostaDoPbm.Descontos>() shouldHaveSize 20
            respostas.filter { it == RespostaDoPbm.Indisponivel } shouldHaveSize 5
        }
        chamadas() shouldBe 20
        pbm.estado shouldBe State.CLOSED
    }

    test("meio-aberto: 4 de 5 testes com falha reabrem, 5 sucessos fecham") {
        val pbm = pbm()
        responder(serverError())
        repeat(20) { pbm.consultar() }
        Thread.sleep(450)
        responder(okJson(DESCONTO_35))
        pbm.consultar()
        pbm.estado shouldBe State.HALF_OPEN
        responder(serverError())
        repeat(4) { pbm.consultar() }
        pbm.estado shouldBe State.OPEN

        Thread.sleep(450)
        responder(okJson(DESCONTO_35))
        repeat(5) { pbm.consultar() }
        pbm.estado shouldBe State.CLOSED
    }

    test("tempo limite conta como falha e não é tentado de novo") {
        responder(okJson(DESCONTO_35).withFixedDelay(800))
        pbm().consultar() shouldBe RespostaDoPbm.Indisponivel
        chamadas() shouldBe 1
    }

    test("erro de rede passageiro é tentado mais uma vez") {
        servidor.stubFor(
            post("/elegibilidades").inScenario("rede").whenScenarioStateIs(Scenario.STARTED)
                .willReturn(aResponse().withFault(Fault.EMPTY_RESPONSE)).willSetStateTo("voltou"),
        )
        servidor.stubFor(
            post("/elegibilidades").inScenario("rede").whenScenarioStateIs("voltou").willReturn(okJson(DESCONTO_35)),
        )
        pbm().consultar() shouldBe RespostaDoPbm.Descontos(mapOf(ARTERIS to BigDecimal(35)))
    }

    test("percentual fora de 0 a 90 é recusado") {
        responder(okJson("""{"descontos":[{"sku":"$ARTERIS","percentual":100}]}"""))
        pbm().consultar() shouldBe RespostaDoPbm.Indisponivel
    }
})
