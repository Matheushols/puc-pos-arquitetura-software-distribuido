package br.pucminas.trilha.busca.indice;

import br.pucminas.trilha.busca.destaques.DestaquesDoCatalogo;
import br.pucminas.trilha.busca.dominio.Consulta;
import br.pucminas.trilha.busca.dominio.CursoEncontrado;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

/**
 * T18: with OpenSearch down the search page still answers, with the featured courses of the Catalogo and a notice.
 * A circuit breaker spares every request from waiting for the time limit of a dead index.
 */
@Service
public class Busca {

    private static final Logger LOG = LoggerFactory.getLogger(Busca.class);
    static final String AVISO_DESTAQUES = "A busca está indisponível no momento. Veja os cursos em destaque.";
    static final String AVISO_SEM_RESULTADOS = "A busca está indisponível no momento. Tente de novo em instantes.";

    private final IndiceDeCursos indice;
    private final DestaquesDoCatalogo destaques;
    private final CircuitBreaker disjuntor = CircuitBreaker.of("opensearch", CircuitBreakerConfig.custom()
            .slidingWindowSize(10).minimumNumberOfCalls(3).failureRateThreshold(50)
            .waitDurationInOpenState(Duration.ofSeconds(15)).build());

    public Busca(IndiceDeCursos indice, DestaquesDoCatalogo destaques) {
        this.indice = indice;
        this.destaques = destaques;
    }

    public Resultado buscar(Consulta consulta) {
        try {
            return new Resultado(Fonte.INDICE, null, disjuntor.executeSupplier(() -> indice.buscar(consulta)));
        } catch (RuntimeException e) {
            LOG.warn("OpenSearch indisponível, plano B com os destaques do Catálogo: {}", e.getMessage());
            List<CursoEncontrado> doCatalogo = destaques.destaques();
            return new Resultado(Fonte.DESTAQUES, doCatalogo.isEmpty() ? AVISO_SEM_RESULTADOS : AVISO_DESTAQUES,
                    doCatalogo);
        }
    }

    public enum Fonte { INDICE, DESTAQUES }

    public record Resultado(Fonte fonte, String aviso, List<CursoEncontrado> cursos) {
    }
}
