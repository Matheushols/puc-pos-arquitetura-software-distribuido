package br.pucminas.balcao.descontos.pbm

import io.github.resilience4j.bulkhead.Bulkhead
import io.github.resilience4j.bulkhead.BulkheadConfig
import io.github.resilience4j.bulkhead.BulkheadFullException
import io.github.resilience4j.circuitbreaker.CallNotPermittedException
import io.github.resilience4j.circuitbreaker.CircuitBreaker
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig.SlidingWindowType
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry
import io.github.resilience4j.micrometer.tagged.TaggedCircuitBreakerMetrics
import io.github.resilience4j.retry.Retry
import io.github.resilience4j.retry.RetryConfig
import io.micrometer.core.instrument.MeterRegistry
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.web.client.ResourceAccessException
import java.math.BigDecimal
import java.net.http.HttpTimeoutException

/** What came out of asking the PBM: the caller decides the plan B. */
sealed interface RespostaDoPbm {
    data class Descontos(val porSku: Map<String, BigDecimal>) : RespostaDoPbm
    data object Indisponivel : RespostaDoPbm
}

/**
 * Section 12.2. From the outside in: the bulkhead limits how many threads wait for the PBM, the circuit breaker
 * stops calling when half of the last calls failed, and the retry covers one network hiccup. A call refused by the
 * bulkhead never reaches the breaker, so being busy does not count as a failure of the PBM.
 */
@Component
class PbmProtegido(private val cliente: ClienteDoPbm, propriedades: PbmProperties, metricas: MeterRegistry) {

    private val log = LoggerFactory.getLogger(javaClass)

    private val compartimento = Bulkhead.of(
        "pbm",
        BulkheadConfig.custom().maxConcurrentCalls(propriedades.chamadasSimultaneas).build(),
    )
    private val registro = CircuitBreakerRegistry.of(
        CircuitBreakerConfig.custom()
            .slidingWindowType(SlidingWindowType.COUNT_BASED)
            .slidingWindowSize(propriedades.janela)
            .minimumNumberOfCalls(propriedades.janela)
            .failureRateThreshold(propriedades.percentualDeFalhas)
            .waitDurationInOpenState(propriedades.tempoAberto)
            .permittedNumberOfCallsInHalfOpenState(propriedades.chamadasDeTeste)
            .build(),
    )
    private val disjuntor: CircuitBreaker = registro.circuitBreaker("pbm")
    private val novaTentativa = Retry.of(
        "pbm",
        RetryConfig.custom<Any>().maxAttempts(2).waitDuration(propriedades.esperaDaNovaTentativa)
            .retryOnException(::erroDeRede).build(),
    )

    val estado: CircuitBreaker.State get() = disjuntor.state

    init {
        TaggedCircuitBreakerMetrics.ofCircuitBreakerRegistry(registro).bindTo(metricas)
        disjuntor.eventPublisher.onStateTransition {
            log.warn("Circuit breaker do PBM: {} -> {}", it.stateTransition.fromState, it.stateTransition.toState)
        }
    }

    fun consultar(cpf: String, skus: Collection<String>): RespostaDoPbm = try {
        RespostaDoPbm.Descontos(
            compartimento.executeSupplier {
                disjuntor.executeSupplier { novaTentativa.executeSupplier { cliente.consultar(cpf, skus) } }
            },
        )
    } catch (recusada: CallNotPermittedException) {
        RespostaDoPbm.Indisponivel
    } catch (cheio: BulkheadFullException) {
        log.warn("Compartimento do PBM cheio: plano B.")
        RespostaDoPbm.Indisponivel
    } catch (falha: RuntimeException) {
        log.warn("PBM falhou: {}", falha.message)
        RespostaDoPbm.Indisponivel
    }

    /** A timeout is not tried again: the second attempt would only double the load of a slow PBM. */
    private fun erroDeRede(erro: Throwable): Boolean =
        erro is ResourceAccessException && erro.cause !is HttpTimeoutException
}
