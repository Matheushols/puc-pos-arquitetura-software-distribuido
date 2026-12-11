package br.pucminas.aval.orquestrador.fluxo;

import io.temporal.activity.ActivityOptions;
import io.temporal.common.RetryOptions;

import java.time.Duration;

/**
 * Section 9.3. "Novas tentativas" counts the retries, so the attempts are one more; 0 means no limit. Business errors
 * (the 4xx of the services) are never retried: the activities throw them as non-retryable.
 */
public record PoliticasDeTentativa(Grupo padrao, Grupo dinheiro, Grupo compensacao) {

    public static final PoliticasDeTentativa PADRAO = new PoliticasDeTentativa(
            new Grupo(Duration.ofSeconds(10), 5, Duration.ofSeconds(1), Duration.ofSeconds(30)),
            new Grupo(Duration.ofSeconds(15), 3, Duration.ofSeconds(1), Duration.ofSeconds(30)),
            new Grupo(Duration.ofSeconds(15), 0, Duration.ofSeconds(1), Duration.ofMinutes(10)));

    /**
     * @param tentativas     retries after the first attempt; 0 means no limit
     * @param backoffInicial null takes 1 second
     * @param backoffMaximo  null takes 30 seconds
     */
    public record Grupo(Duration timeout, int tentativas, Duration backoffInicial, Duration backoffMaximo) {

        ActivityOptions opcoes() {
            RetryOptions tentativasComEspera = RetryOptions.newBuilder()
                    .setInitialInterval(backoffInicial != null ? backoffInicial : Duration.ofSeconds(1))
                    .setMaximumInterval(backoffMaximo != null ? backoffMaximo : Duration.ofSeconds(30))
                    .setBackoffCoefficient(2.0)
                    .setMaximumAttempts(tentativas == 0 ? 0 : tentativas + 1)
                    .build();
            return ActivityOptions.newBuilder()
                    .setStartToCloseTimeout(timeout)
                    .setRetryOptions(tentativasComEspera)
                    .build();
        }
    }
}
