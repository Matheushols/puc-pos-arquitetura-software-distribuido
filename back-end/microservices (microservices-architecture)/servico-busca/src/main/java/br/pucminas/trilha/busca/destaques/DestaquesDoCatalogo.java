package br.pucminas.trilha.busca.destaques;

import br.pucminas.trilha.busca.dominio.CursoEncontrado;
import br.pucminas.trilha.plataforma.http.ClienteInterno;
import br.pucminas.trilha.plataforma.http.FornecedorDeToken;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

/** contratos/apis/catalogo-destaques.openapi.yaml, consumer side. */
@Component
public class DestaquesDoCatalogo {

    private static final Logger LOG = LoggerFactory.getLogger(DestaquesDoCatalogo.class);

    private final RestClient http;
    private final CircuitBreaker disjuntor = CircuitBreaker.of("catalogo", CircuitBreakerConfig.custom()
            .slidingWindowSize(10).minimumNumberOfCalls(5).failureRateThreshold(50)
            .waitDurationInOpenState(Duration.ofSeconds(30)).build());

    public DestaquesDoCatalogo(CatalogoProperties propriedades, FornecedorDeToken token) {
        this.http = ClienteInterno.criar(propriedades.url(), propriedades.tempoLimite(), token);
    }

    /** @return the featured courses, or an empty list if the Catalogo cannot answer either */
    public List<CursoEncontrado> destaques() {
        try {
            List<CursoResumo> cursos = disjuntor.executeSupplier(() -> http.get().uri("/api/v1/cursos/destaques")
                    .retrieve().body(new ParameterizedTypeReference<List<CursoResumo>>() {
                    }));
            return cursos == null ? List.of() : cursos.stream().map(CursoResumo::paraResultado).toList();
        } catch (RuntimeException e) {
            LOG.warn("Catálogo também indisponível para os destaques: {}", e.getMessage());
            return List.of();
        }
    }

    record CursoResumo(String cursoId, String titulo, String descricao, String categoria, String nivel,
                       BigDecimal precoAvulso, Integer duracaoHoras) {
        CursoEncontrado paraResultado() {
            return new CursoEncontrado(cursoId, titulo, descricao, categoria, nivel, precoAvulso, duracaoHoras, null,
                    0, true);
        }
    }
}
