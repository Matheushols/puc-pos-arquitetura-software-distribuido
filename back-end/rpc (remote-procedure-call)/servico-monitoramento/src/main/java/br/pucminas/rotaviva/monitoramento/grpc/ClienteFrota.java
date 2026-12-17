package br.pucminas.rotaviva.monitoramento.grpc;

import java.time.Duration;
import java.util.Iterator;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import br.pucminas.rotaviva.monitoramento.PropriedadesMonitoramento;
import br.pucminas.rotaviva.monitoramento.avaliacao.ProcessadorDePosicoes;
import br.pucminas.rotaviva.monitoramento.persistencia.AvaliacaoRepository;
import br.pucminas.rotaviva.plataforma.fluxo.EsperaCrescente;
import br.pucminas.rotaviva.plataforma.grpc.FabricaDeCanais;
import br.pucminas.rotaviva.telemetria.v1.PedidoFrota;
import br.pucminas.rotaviva.telemetria.v1.Posicao;
import br.pucminas.rotaviva.telemetria.v1.TelemetriaGrpc;
import io.grpc.Context;
import io.grpc.ManagedChannel;
import io.grpc.StatusRuntimeException;
import jakarta.annotation.PreDestroy;

/**
 * Section 8.2: one long AcompanharFrota call with Ingestao, read in a dedicated thread. The blocking
 * iterator only asks for the next position after the current one is evaluated, so HTTP/2 flow control
 * slows Ingestao down instead of piling positions up here. When the call drops, it reopens from the
 * persisted cursor (desde_ms), with growing waits.
 */
@Component
public class ClienteFrota {

    private static final Logger log = LoggerFactory.getLogger(ClienteFrota.class);

    private final ManagedChannel canal;
    private final TelemetriaGrpc.TelemetriaBlockingStub ingestao;
    private final ProcessadorDePosicoes processador;
    private final CadastroDeVeiculos cadastro;
    private final AvaliacaoRepository avaliacoes;
    private final boolean ativo;
    private final EsperaCrescente espera = new EsperaCrescente(Duration.ofSeconds(1), Duration.ofSeconds(30));
    private volatile Context.CancellableContext chamada;
    private volatile boolean encerrando;
    private Thread leitor;

    public ClienteFrota(FabricaDeCanais canais, PropriedadesMonitoramento propriedades,
            ProcessadorDePosicoes processador, CadastroDeVeiculos cadastro, AvaliacaoRepository avaliacoes) {
        this.canal = canais.criar(propriedades.ingestaoAlvo(), List.of());
        this.ingestao = TelemetriaGrpc.newBlockingStub(canal);
        this.processador = processador;
        this.cadastro = cadastro;
        this.avaliacoes = avaliacoes;
        this.ativo = propriedades.assinarFrota();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void iniciar() {
        if (!ativo) {
            return;
        }
        leitor = Thread.ofPlatform().name("fluxo-da-frota").daemon().start(this::acompanharSempre);
    }

    private void acompanharSempre() {
        while (!encerrando) {
            try {
                acompanharUmaVez();
            } catch (StatusRuntimeException e) {
                if (encerrando) {
                    return;
                }
                Duration pausa = espera.proxima();
                log.warn("fluxo da frota caiu ({}), reabrindo em {} s", e.getStatus().getCode(), pausa.toSeconds());
                dormir(pausa);
            } catch (RuntimeException e) {
                log.error("falha ao avaliar posicao; reabrindo o fluxo a partir do cursor", e);
                dormir(espera.proxima());
            }
        }
    }

    private void acompanharUmaVez() {
        long desde = avaliacoes.cursor();
        chamada = Context.current().withCancellation();
        Context anterior = chamada.attach();
        try {
            Iterator<Posicao> posicoes = ingestao.acompanharFrota(PedidoFrota.newBuilder().setDesdeMs(desde).build());
            log.info("fluxo da frota aberto desde {}", desde);
            boolean primeira = true;
            while (posicoes.hasNext()) {
                Posicao posicao = posicoes.next();
                if (primeira) {
                    espera.zerar();
                    primeira = false;
                }
                processador.processar(posicao, cadastro.motoristaDe(posicao.getVeiculoId()));
            }
        } finally {
            chamada.detach(anterior);
            chamada.cancel(null);
        }
    }

    private void dormir(Duration pausa) {
        try {
            Thread.sleep(pausa);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            encerrando = true;
        }
    }

    @PreDestroy
    void encerrar() throws InterruptedException {
        encerrando = true;
        Context.CancellableContext atual = chamada;
        if (atual != null) {
            atual.cancel(null);
        }
        if (leitor != null) {
            leitor.join(5_000);
        }
        canal.shutdownNow();
    }
}
