package br.pucminas.trilha.gateway;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A token bucket per user (the token's sub) or per IP for anonymous calls. In memory, as in the Volta: each gateway
 * instance counts its own requests and does not depend on Redis.
 */
@Component
public class LimiteDeRequisicoesFilter implements GlobalFilter, Ordered {

    private static final long MINUTO_MS = 60_000;

    private final GatewayProperties propriedades;
    private final Clock relogio;
    private final Map<String, Balde> baldes = new ConcurrentHashMap<>();

    public LimiteDeRequisicoesFilter(GatewayProperties propriedades) {
        this.propriedades = propriedades;
        this.relogio = Clock.systemUTC();
    }

    @Override
    public Mono<Void> filter(ServerWebExchange troca, GatewayFilterChain cadeia) {
        return ReactiveSecurityContextHolder.getContext()
                .map(contexto -> "usuario:" + contexto.getAuthentication().getName())
                .defaultIfEmpty("ip:" + ip(troca))
                .flatMap(chave -> {
                    Balde balde = baldes.computeIfAbsent(chave,
                            k -> new Balde(propriedades.limitePorMinuto(), relogio.millis()));
                    if (!balde.consumir(relogio.millis())) {
                        troca.getResponse().getHeaders().set("Retry-After", "60");
                        return Problemas.responder(troca, HttpStatus.TOO_MANY_REQUESTS, "Limite de requisições",
                                "Limite de %d requisições por minuto atingido.".formatted(propriedades.limitePorMinuto()));
                    }
                    return cadeia.filter(troca);
                });
    }

    private static String ip(ServerWebExchange troca) {
        InetSocketAddress origem = troca.getRequest().getRemoteAddress();
        return origem == null ? "desconhecido" : origem.getAddress().getHostAddress();
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 20;
    }

    /** Refills continuously, up to the limit per minute. */
    static final class Balde {

        private final int capacidade;
        private double fichas;
        private long ultimaRecarga;

        Balde(int capacidade, long agora) {
            this.capacidade = capacidade;
            this.fichas = capacidade;
            this.ultimaRecarga = agora;
        }

        synchronized boolean consumir(long agora) {
            fichas = Math.min(capacidade, fichas + (agora - ultimaRecarga) * (double) capacidade / MINUTO_MS);
            ultimaRecarga = agora;
            if (fichas < 1) {
                return false;
            }
            fichas--;
            return true;
        }
    }
}
