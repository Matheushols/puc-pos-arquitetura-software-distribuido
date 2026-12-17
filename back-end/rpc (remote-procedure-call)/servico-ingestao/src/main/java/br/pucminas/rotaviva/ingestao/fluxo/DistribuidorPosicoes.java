package br.pucminas.rotaviva.ingestao.fluxo;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import org.springframework.stereotype.Component;

import br.pucminas.rotaviva.plataforma.fluxo.FluxoDoAssinante;
import br.pucminas.rotaviva.telemetria.v1.Posicao;

/**
 * Sends every accepted position to whoever is following it: one vehicle (AcompanharVeiculo, the panel)
 * or the whole fleet (AcompanharFrota, Monitoramento).
 */
@Component
public class DistribuidorPosicoes {

    private final Set<Assinatura> assinaturas = ConcurrentHashMap.newKeySet();

    public void publicar(Posicao posicao) {
        for (Assinatura assinatura : assinaturas) {
            if (assinatura.interessa(posicao)) {
                assinatura.entregar(posicao);
            }
        }
    }

    public void acompanharVeiculo(int veiculoId, FluxoDoAssinante<Posicao> fluxo) {
        registrar(new Assinatura(veiculoId, fluxo, false));
    }

    /**
     * Fleet stream resuming from the database (section 8.2). The subscription starts before the reading, and
     * what is published meanwhile waits until the stored positions are sent, so each vehicle's positions keep
     * their order; positions that come both ways are repeated and the subscriber skips them by instant.
     *
     * @param reenviarGuardadas reads the stored positions received since desde_ms and hands them over
     */
    public void acompanharFrota(FluxoDoAssinante<Posicao> fluxo, Consumer<Consumer<Posicao>> reenviarGuardadas) {
        Assinatura assinatura = new Assinatura(null, fluxo, true);
        registrar(assinatura);
        reenviarGuardadas.accept(fluxo::enviar);
        assinatura.liberarRetidas();
    }

    public int assinantes() {
        return assinaturas.size();
    }

    private void registrar(Assinatura assinatura) {
        assinaturas.add(assinatura);
        assinatura.fluxo.aoEncerrar(() -> assinaturas.remove(assinatura));
    }

    private static final class Assinatura {
        private final Integer veiculoId;
        private final FluxoDoAssinante<Posicao> fluxo;
        private List<Posicao> retidas;

        private Assinatura(Integer veiculoId, FluxoDoAssinante<Posicao> fluxo, boolean reterAteRetomar) {
            this.veiculoId = veiculoId;
            this.fluxo = fluxo;
            this.retidas = reterAteRetomar ? new ArrayList<>() : null;
        }

        private boolean interessa(Posicao posicao) {
            return veiculoId == null || veiculoId == posicao.getVeiculoId();
        }

        private synchronized void entregar(Posicao posicao) {
            if (retidas != null) {
                retidas.add(posicao);
            } else {
                fluxo.enviar(posicao);
            }
        }

        private synchronized void liberarRetidas() {
            retidas.forEach(fluxo::enviar);
            retidas = null;
        }
    }
}
