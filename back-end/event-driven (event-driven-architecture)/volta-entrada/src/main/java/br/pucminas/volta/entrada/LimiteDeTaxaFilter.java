package br.pucminas.volta.entrada;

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
 * A token bucket per API key, and one shared by every public webhook. In memory: each instance of the entry API
 * counts its own requests, and it keeps working when Redis is down.
 */
@Component
public class LimiteDeTaxaFilter implements GlobalFilter, Ordered {

    private static final long MINUTO_MS = 60_000;
    private static final String BALDE_DOS_WEBHOOKS = "webhooks";

    private final EntradaProperties propriedades;
    private final Clock relogio;
    private final Map<String, Balde> baldes = new ConcurrentHashMap<>();

    public LimiteDeTaxaFilter(EntradaProperties propriedades, Clock relogio) {
        this.propriedades = propriedades;
        this.relogio = relogio;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange troca, GatewayFilterChain cadeia) {
        EntradaProperties.Cliente cliente = troca.getAttribute(AutenticacaoFilter.ATRIBUTO_CLIENTE);
        boolean webhook = RotasPublicas.webhook(troca.getRequest().getPath().value());
        if (cliente == null && !webhook) {
            return cadeia.filter(troca);
        }
        int limite = webhook ? propriedades.limiteWebhooksPorMinuto() : propriedades.limitePorMinuto();
        String chave = webhook ? BALDE_DOS_WEBHOOKS : "cliente:" + cliente.chave();
        Balde balde = baldes.computeIfAbsent(chave, k -> new Balde(limite, relogio.millis()));
        if (!balde.consumir(relogio.millis())) {
            troca.getResponse().getHeaders().set("Retry-After", "60");
            return Problemas.responder(troca, HttpStatus.TOO_MANY_REQUESTS, "Limite de requisições",
                    "Limite de %d requisições por minuto atingido.".formatted(limite));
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
