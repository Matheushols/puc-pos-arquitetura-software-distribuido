package br.pucminas.martelo.tempo_real.sessoes;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;

/** The connections of this instance, and which auction each one is watching. */
@Component
public class RegistroSessoes {

    private final Map<String, SessaoCliente> todas = new ConcurrentHashMap<>();
    private final Map<String, String> leilaoDaSessao = new ConcurrentHashMap<>();
    private final Map<String, Set<SessaoCliente>> porLeilao = new ConcurrentHashMap<>();
    private final MeterRegistry metricas;

    RegistroSessoes(MeterRegistry metricas) {
        this.metricas = metricas;
        Gauge.builder("martelo.conexoes", todas, Map::size).description("Conexões abertas nesta instância")
                .register(metricas);
    }

    public void abrir(SessaoCliente sessao) {
        todas.put(sessao.id(), sessao);
    }

    public void fechar(SessaoCliente sessao, CloseStatus motivo) {
        todas.remove(sessao.id());
        metricas.counter("martelo.sessoes.fechadas", "codigo", Integer.toString(motivo.getCode())).increment();
    }

    public Optional<SessaoCliente> porId(String id) {
        return Optional.ofNullable(todas.get(id));
    }

    public Collection<SessaoCliente> todas() {
        return List.copyOf(todas.values());
    }

    public void entrar(SessaoCliente sessao, String leilao) {
        leilaoDaSessao.put(sessao.id(), leilao);
        porLeilao.computeIfAbsent(leilao, codigo -> ConcurrentHashMap.newKeySet()).add(sessao);
    }

    /** The auction it was watching, if any. */
    public Optional<String> sair(SessaoCliente sessao) {
        String leilao = leilaoDaSessao.remove(sessao.id());
        if (leilao != null) {
            porLeilao.computeIfPresent(leilao, (codigo, sessoes) -> {
                sessoes.remove(sessao);
                return sessoes.isEmpty() ? null : sessoes;
            });
        }
        return Optional.ofNullable(leilao);
    }

    public Optional<String> leilaoDe(SessaoCliente sessao) {
        return Optional.ofNullable(leilaoDaSessao.get(sessao.id()));
    }

    public Set<SessaoCliente> doLeilao(String leilao) {
        return porLeilao.getOrDefault(leilao, Set.of());
    }

    public Set<String> leiloes() {
        return Set.copyOf(porLeilao.keySet());
    }
}
