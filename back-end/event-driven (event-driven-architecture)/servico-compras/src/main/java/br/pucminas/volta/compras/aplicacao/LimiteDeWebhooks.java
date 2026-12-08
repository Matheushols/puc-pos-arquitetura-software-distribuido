package br.pucminas.volta.compras.aplicacao;

import br.pucminas.volta.compras.config.ComprasProperties;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Section 11.1 without Redis: one counter per store and minute, in memory. Each instance of Compras counts only
 * what it received, so with N instances a store can send up to N times the limit.
 */
@Component
public class LimiteDeWebhooks {

    private final Clock relogio;
    private final int limitePorMinuto;
    private final Map<String, AtomicLong> contadores = new ConcurrentHashMap<>();

    public LimiteDeWebhooks(Clock relogio, ComprasProperties propriedades) {
        this.relogio = relogio;
        this.limitePorMinuto = propriedades.limiteWebhooksPorMinuto();
    }

    public void contar(UUID lojaId) {
        long segundo = relogio.instant().getEpochSecond();
        long minuto = segundo / 60;
        String sufixo = ":" + minuto;
        contadores.keySet().removeIf(chave -> !chave.endsWith(sufixo));
        long recebidos = contadores.computeIfAbsent(lojaId + sufixo, chave -> new AtomicLong()).incrementAndGet();
        if (recebidos > limitePorMinuto) {
            throw new LimiteExcedidoException(60 - segundo % 60);
        }
    }
}
