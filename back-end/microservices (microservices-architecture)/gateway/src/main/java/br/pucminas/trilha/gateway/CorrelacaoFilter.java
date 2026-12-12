package br.pucminas.trilha.gateway;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Every request gets an X-Correlacao-Id (or keeps a valid one from the client), sent to the service and returned to
 * the client. The traceparent is created and propagated by the OpenTelemetry agent.
 */
@Component
public class CorrelacaoFilter implements GlobalFilter, Ordered {

    static final String CABECALHO = "X-Correlacao-Id";
    private static final Pattern UUID_VALIDO = Pattern.compile("^[0-9a-fA-F-]{36}$");

    @Override
    public Mono<Void> filter(ServerWebExchange troca, GatewayFilterChain cadeia) {
        String recebido = troca.getRequest().getHeaders().getFirst(CABECALHO);
        String correlacao = recebido != null && UUID_VALIDO.matcher(recebido).matches()
                ? recebido : UUID.randomUUID().toString();
        troca.getResponse().getHeaders().set(CABECALHO, correlacao);
        return cadeia.filter(troca.mutate()
                .request(pedido -> pedido.headers(cabecalhos -> cabecalhos.set(CABECALHO, correlacao)))
                .build());
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
