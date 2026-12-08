package br.pucminas.pulso.entrada;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Section 17: a robot booking every spot when reservations open is stopped per API key.
 * A token bucket per key, in memory: each instance of the entry API counts its own requests.
 */
@Component
public class LimiteDeTaxaFilter implements GlobalFilter, Ordered {

    private static final long MINUTO_MS = 60_000;

    private final int limitePorMinuto;
    private final Clock relogio;
    private final Map<String, Balde> baldes = new ConcurrentHashMap<>();

    public LimiteDeTaxaFilter(EntradaProperties propriedades, Clock relogio) {
        this.limitePorMinuto = propriedades.limitePorMinuto();
        this.relogio = relogio;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange troca, GatewayFilterChain cadeia) {
        EntradaProperties.Cliente cliente = troca.getAttribute(AutenticacaoFilter.ATRIBUTO_CLIENTE);
        if (cliente == null) {
            return cadeia.filter(troca);
        }
        Balde balde = baldes.computeIfAbsent(cliente.chave(), chave -> new Balde(limitePorMinuto, relogio.millis()));
        if (!balde.consumir(relogio.millis())) {
            troca.getResponse().getHeaders().set("Retry-After", "60");
            return Problemas.responder(troca, HttpStatus.TOO_MANY_REQUESTS, "Limite de requisições",
                    "Limite de %d requisições por minuto atingido.".formatted(limitePorMinuto));
        }
        return cadeia.filter(troca);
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
