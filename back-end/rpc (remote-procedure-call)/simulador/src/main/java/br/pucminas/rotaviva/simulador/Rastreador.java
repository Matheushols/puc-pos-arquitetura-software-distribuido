package br.pucminas.rotaviva.simulador;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import br.pucminas.rotaviva.telemetria.v1.Posicao;
import br.pucminas.rotaviva.telemetria.v1.ResumoEnvio;
import br.pucminas.rotaviva.telemetria.v1.TelemetriaGrpc;

/**
 * The tracker of one truck: a position every interval, kept in a buffer while there is no signal
 * (up to 2000, the oldest dropped first) and sent in EnviarPosicoes calls of about 5 minutes. After a
 * period without signal, the whole backlog goes in one call, as in the mountain range of section 16.4.
 */
final class Rastreador implements Runnable {

    private static final Logger log = LoggerFactory.getLogger(Rastreador.class);

    private final Caminhao caminhao;
    private final TelemetriaGrpc.TelemetriaStub telemetria;
    private final Controles controles;
    private final PropriedadesSimulador propriedades;
    private final Clock relogio;
    private final Deque<Posicao> buffer = new ArrayDeque<>();
    private Envio envio;
    private boolean voltandoDoSemSinal;
    private volatile boolean parar;

    Rastreador(Caminhao caminhao, TelemetriaGrpc.TelemetriaStub telemetria, Controles controles,
            PropriedadesSimulador propriedades, Clock relogio) {
        this.caminhao = caminhao;
        this.telemetria = telemetria;
        this.controles = controles;
        this.propriedades = propriedades;
        this.relogio = relogio;
    }

    @Override
    public void run() {
        while (!parar) {
            passo();
            if (!dormir(propriedades.intervalo())) {
                return;
            }
        }
    }

    /** One interval: a new position, then send what is kept, unless the signal is gone. */
    void passo() {
        int veiculo = caminhao.veiculoId();
        guardar(caminhao.andar(propriedades.intervalo(), relogio.instant(), controles.desviado(veiculo)));
        if (controles.semSinal(veiculo)) {
            perderSinal();
        } else {
            enviarOQueEstaGuardado();
        }
    }

    int guardadas() {
        return buffer.size();
    }

    void parar() {
        parar = true;
    }

    private void guardar(Posicao posicao) {
        if (buffer.size() >= propriedades.buffer()) {
            buffer.pollFirst();
            log.warn("veiculo {}: buffer cheio, posicao mais antiga descartada", caminhao.veiculoId());
        }
        buffer.addLast(posicao);
    }

    private void perderSinal() {
        voltandoDoSemSinal = true;
        if (envio != null) {
            log.info("veiculo {}: sem sinal, {} posicoes no buffer", caminhao.veiculoId(), buffer.size());
            envio.cair();
            devolver(envio.naoConfirmadas());
            envio = null;
        }
    }

    private void enviarOQueEstaGuardado() {
        if (envio != null && envio.caiu()) {
            log.warn("veiculo {}: envio caiu, reenviando o que nao foi confirmado", caminhao.veiculoId());
            devolver(envio.naoConfirmadas());
            envio = null;
        }
        while (!buffer.isEmpty()) {
            if (envio == null) {
                // back from no signal: the backlog goes alone, so its summary shows what was kept
                int limite = voltandoDoSemSinal ? buffer.size() : Math.max(propriedades.porLote(), buffer.size());
                envio = new Envio(telemetria, limite);
                voltandoDoSemSinal = false;
            }
            envio.enviar(buffer.pollFirst());
            if (envio.cheio()) {
                concluirEnvio();
            }
        }
    }

    private void concluirEnvio() {
        Envio atual = envio;
        envio = null;
        try {
            ResumoEnvio resumo = atual.fechar();
            log.info("ResumoEnvio veiculo={} recebidas: {} aceitas: {} duplicadas: {} ultimo_instante_ms: {}",
                    caminhao.veiculoId(), resumo.getRecebidas(), resumo.getAceitas(), resumo.getDuplicadas(),
                    resumo.getUltimoInstanteMs());
        } catch (ExecutionException | TimeoutException e) {
            log.warn("veiculo {}: envio sem resumo ({}), as posicoes serao reenviadas", caminhao.veiculoId(),
                    e.getCause() == null ? e.toString() : e.getCause().getMessage());
            devolver(atual.naoConfirmadas());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            parar = true;
        }
    }

    /** Unconfirmed positions go back to the front of the buffer, in their original order. */
    private void devolver(List<Posicao> posicoes) {
        for (int i = posicoes.size() - 1; i >= 0; i--) {
            buffer.addFirst(posicoes.get(i));
        }
        while (buffer.size() > propriedades.buffer()) {
            buffer.pollFirst();
        }
    }

    private boolean dormir(Duration pausa) {
        try {
            Thread.sleep(pausa);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
