package br.pucminas.despacha.nucleo.plugins;

import br.pucminas.despacha.nucleo.dominio.StatusResultado;
import br.pucminas.despacha.nucleo.erros.TransportadoraIndisponivelException;
import br.pucminas.despacha.spi.NaoAtende;
import br.pucminas.despacha.spi.PedidoCotacao;
import br.pucminas.despacha.spi.PluginTransportadora;
import br.pucminas.despacha.spi.ResultadoCotacao;

import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Calls plugins without letting one of them hold the others back: one virtual thread per call (RN07),
 * a time limit per call (RN08), failures isolated (RN09) and counted by each plugin's circuit breaker (RN10).
 */
public class ExecutorPlugins implements AutoCloseable {

    private static final Logger LOG = System.getLogger(ExecutorPlugins.class.getName());

    private final ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor();
    private final Duration tempoLimite;

    public ExecutorPlugins(Duration tempoLimite) {
        this.tempoLimite = tempoLimite;
    }

    /** Asks every plugin at the same time; the whole call lasts as long as the slowest one, capped by the limit. */
    public List<RespostaPlugin> cotar(List<PluginDaLoja> plugins, PedidoCotacao pedido) {
        List<Chamada> chamadas = new ArrayList<>();
        for (PluginDaLoja daLoja : plugins) {
            PluginCarregado plugin = daLoja.plugin();
            Future<Tentativa> futuro = plugin.disjuntor().permiteChamada()
                    ? threads.submit(() -> tentar(() -> plugin.plugin().cotar(pedido, daLoja.configuracao())))
                    : null;
            chamadas.add(new Chamada(plugin, futuro));
        }
        long prazoFinal = System.nanoTime() + tempoLimite.toNanos();
        return chamadas.stream().map(chamada -> aguardar(chamada, prazoFinal)).toList();
    }

    /**
     * One call where there is no alternative to fall back on, such as creating a shipment.
     * Any failure, timeout or open breaker becomes a {@link TransportadoraIndisponivelException}.
     */
    public <T> T executar(PluginCarregado plugin, Function<PluginTransportadora, T> chamada) {
        if (!plugin.disjuntor().permiteChamada()) {
            throw new TransportadoraIndisponivelException(
                    "%s está suspensa por falhas seguidas. Tente de novo em instantes.".formatted(plugin.nome()), null);
        }
        Future<T> futuro = threads.submit(() -> chamada.apply(plugin.plugin()));
        try {
            T resultado = futuro.get(tempoLimite.toNanos(), TimeUnit.NANOSECONDS);
            plugin.disjuntor().registrarSucesso();
            return resultado;
        } catch (ExecutionException | TimeoutException erro) {
            futuro.cancel(true);
            plugin.disjuntor().registrarFalha();
            Throwable causa = erro instanceof ExecutionException ? erro.getCause() : erro;
            LOG.log(Level.WARNING, "Plugin " + plugin.id() + " falhou numa chamada", causa);
            throw new TransportadoraIndisponivelException("%s não respondeu.".formatted(plugin.nome()), causa);
        } catch (InterruptedException erro) {
            futuro.cancel(true);
            Thread.currentThread().interrupt();
            throw new TransportadoraIndisponivelException("A chamada a %s foi interrompida.".formatted(plugin.nome()), erro);
        }
    }

    @Override
    public void close() {
        threads.shutdownNow();
    }

    private RespostaPlugin aguardar(Chamada chamada, long prazoFinal) {
        PluginCarregado plugin = chamada.plugin();
        if (chamada.futuro() == null) {
            return new RespostaPlugin(plugin, StatusResultado.SUSPENSO, null, 0);
        }
        try {
            Tentativa tentativa = chamada.futuro().get(Math.max(0, prazoFinal - System.nanoTime()), TimeUnit.NANOSECONDS);
            return concluir(plugin, tentativa);
        } catch (TimeoutException erro) {
            chamada.futuro().cancel(true);
            plugin.disjuntor().registrarFalha();
            LOG.log(Level.WARNING, "Plugin {0} passou do tempo limite de {1} ms", plugin.id(), tempoLimite.toMillis());
            return new RespostaPlugin(plugin, StatusResultado.TEMPO_ESGOTADO, null, tempoLimite.toMillis());
        } catch (ExecutionException erro) {
            plugin.disjuntor().registrarFalha();
            return new RespostaPlugin(plugin, StatusResultado.FALHOU, null, 0);
        } catch (InterruptedException erro) {
            chamada.futuro().cancel(true);
            Thread.currentThread().interrupt();
            return new RespostaPlugin(plugin, StatusResultado.FALHOU, null, 0);
        }
    }

    private static RespostaPlugin concluir(PluginCarregado plugin, Tentativa tentativa) {
        if (tentativa.erro() != null || tentativa.resultado() == null) {
            plugin.disjuntor().registrarFalha();
            LOG.log(Level.WARNING, "Plugin " + plugin.id() + " falhou ao cotar", tentativa.erro());
            return new RespostaPlugin(plugin, StatusResultado.FALHOU, null, tentativa.duracaoMs());
        }
        plugin.disjuntor().registrarSucesso();
        StatusResultado status = tentativa.resultado() instanceof NaoAtende
                ? StatusResultado.NAO_ATENDE
                : StatusResultado.ATENDE;
        return new RespostaPlugin(plugin, status, tentativa.resultado(), tentativa.duracaoMs());
    }

    /** Runs inside the plugin's virtual thread, so the measured time is the plugin's own. */
    private static Tentativa tentar(Supplier<ResultadoCotacao> cotacao) {
        long inicio = System.nanoTime();
        try {
            ResultadoCotacao resultado = cotacao.get();
            return new Tentativa(resultado, null, milissegundosDesde(inicio));
        } catch (RuntimeException erro) {
            return new Tentativa(null, erro, milissegundosDesde(inicio));
        }
    }

    private static long milissegundosDesde(long inicioNanos) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - inicioNanos);
    }

    private record Chamada(PluginCarregado plugin, Future<Tentativa> futuro) {
    }

    private record Tentativa(ResultadoCotacao resultado, Throwable erro, long duracaoMs) {
    }
}
