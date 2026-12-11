package br.pucminas.aval.orquestrador.atividades.http;

import io.temporal.failure.ApplicationFailure;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

import java.util.function.Supplier;

/**
 * Turns the answer of a service into what the engine understands: a 4xx is a business answer that retrying will not
 * change (non-retryable); anything else, including a 503 or a timeout, is retried by the activity's policy.
 */
final class Chamadas {

    static final String TIPO_NEGOCIO = "NEGOCIO";
    static final String TIPO_INDISPONIVEL = "INDISPONIVEL";

    private Chamadas() {
    }

    static <T> T executar(String operacao, Supplier<T> chamada) {
        try {
            return chamada.get();
        } catch (HttpClientErrorException e) {
            throw ApplicationFailure.newNonRetryableFailure(
                    operacao + " recusado (" + e.getStatusCode().value() + "): " + e.getResponseBodyAsString(), TIPO_NEGOCIO);
        } catch (RestClientException e) {
            throw ApplicationFailure.newFailure(operacao + " indisponível: " + e.getMessage(), TIPO_INDISPONIVEL);
        }
    }

    static void executar(String operacao, Runnable chamada) {
        executar(operacao, () -> {
            chamada.run();
            return null;
        });
    }
}
