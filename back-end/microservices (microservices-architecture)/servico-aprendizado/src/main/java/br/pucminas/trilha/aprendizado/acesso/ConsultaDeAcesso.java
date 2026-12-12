package br.pucminas.trilha.aprendizado.acesso;

import br.pucminas.trilha.plataforma.erros.IndisponivelException;
import br.pucminas.trilha.plataforma.http.ClienteInterno;
import br.pucminas.trilha.plataforma.http.FornecedorDeToken;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * contratos/apis/assinaturas-acessos.openapi.yaml, consumer side. 300 ms time limit, a circuit breaker, and positive
 * answers cached for 5 minutes. When Assinaturas cannot answer the enrollment gets a 503 with Retry-After (T17).
 */
@Component
public class ConsultaDeAcesso {

    private final RestClient http;
    private final CircuitBreaker disjuntor;
    private final AcessoProperties propriedades;
    private final Clock relogio;
    private final Map<String, Positivo> cache = new ConcurrentHashMap<>();

    public ConsultaDeAcesso(AcessoProperties propriedades, FornecedorDeToken token, Clock relogio) {
        this.propriedades = propriedades;
        this.relogio = relogio;
        this.http = ClienteInterno.criar(propriedades.url(), propriedades.tempoLimite(), token);
        this.disjuntor = CircuitBreaker.of("assinaturas", CircuitBreakerConfig.custom()
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(propriedades.disjuntorAberto())
                .build());
    }

    /** @return the origin of the access, or empty if Assinaturas says the student has none */
    public Optional<String> origemDoAcesso(String alunoId, String cursoId) {
        String chave = alunoId + "|" + cursoId;
        Positivo guardado = cache.get(chave);
        if (guardado != null && guardado.validoAte().isAfter(relogio.instant())) {
            return Optional.of(guardado.origem());
        }
        Resposta resposta = consultar(alunoId, cursoId);
        if (resposta == null || !resposta.acesso()) {
            return Optional.empty();
        }
        cache.put(chave, new Positivo(resposta.origem(), relogio.instant().plus(propriedades.cachePositivo())));
        return Optional.of(resposta.origem());
    }

    /** A refund undoes the access: the cached positive answer must not outlive it. */
    public void esquecer(String alunoId) {
        cache.keySet().removeIf(chave -> chave.startsWith(alunoId + "|"));
    }

    private Resposta consultar(String alunoId, String cursoId) {
        try {
            return disjuntor.executeSupplier(() -> http.get()
                    .uri(u -> u.path("/api/v1/acessos").queryParam("alunoId", alunoId).queryParam("cursoId", cursoId)
                            .build())
                    .retrieve()
                    .body(Resposta.class));
        } catch (CallNotPermittedException e) {
            throw new IndisponivelException("O serviço de Assinaturas está indisponível. Tente em alguns segundos.",
                    propriedades.disjuntorAberto());
        } catch (RuntimeException e) {
            throw new IndisponivelException("Não foi possível confirmar o acesso agora. Tente em alguns segundos.",
                    java.time.Duration.ofSeconds(5));
        }
    }

    record Resposta(boolean acesso, String origem, UUID referenciaId) {
    }

    private record Positivo(String origem, Instant validoAte) {
    }
}
