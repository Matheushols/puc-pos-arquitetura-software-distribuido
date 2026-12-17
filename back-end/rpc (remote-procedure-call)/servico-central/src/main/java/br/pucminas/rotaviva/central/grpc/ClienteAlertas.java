package br.pucminas.rotaviva.central.grpc;

import java.time.Duration;
import java.util.Iterator;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import br.pucminas.rotaviva.central.PropriedadesCentral;
import br.pucminas.rotaviva.central.canal.SessoesMotoristas;
import br.pucminas.rotaviva.central.v1.AvisoJornada;
import br.pucminas.rotaviva.central.v1.MensagemCentral;
import br.pucminas.rotaviva.monitoramento.v1.Alerta;
import br.pucminas.rotaviva.monitoramento.v1.AlertasGrpc;
import br.pucminas.rotaviva.monitoramento.v1.FiltroAlertas;
import br.pucminas.rotaviva.monitoramento.v1.StatusAlerta;
import br.pucminas.rotaviva.monitoramento.v1.TipoAlerta;
import br.pucminas.rotaviva.plataforma.fluxo.EsperaCrescente;
import br.pucminas.rotaviva.plataforma.grpc.FabricaDeCanais;
import io.grpc.Context;
import io.grpc.ManagedChannel;
import io.grpc.StatusRuntimeException;
import jakarta.annotation.PreDestroy;

/**
 * Follows Monitoramento's alerts (server streaming between services) and forwards the driving-time
 * warnings to the driver's app through the channel (section 16.6).
 */
@Component
public class ClienteAlertas {

    private static final Logger log = LoggerFactory.getLogger(ClienteAlertas.class);

    private final ManagedChannel canal;
    private final AlertasGrpc.AlertasBlockingStub monitoramento;
    private final SessoesMotoristas sessoes;
    private final boolean ativo;
    private final EsperaCrescente espera = new EsperaCrescente(Duration.ofSeconds(1), Duration.ofSeconds(30));
    private volatile Context.CancellableContext chamada;
    private volatile boolean encerrando;

    public ClienteAlertas(FabricaDeCanais canais, PropriedadesCentral propriedades, SessoesMotoristas sessoes) {
        this.canal = canais.criar(propriedades.monitoramentoAlvo(), List.of());
        this.monitoramento = AlertasGrpc.newBlockingStub(canal);
        this.sessoes = sessoes;
        this.ativo = propriedades.ouvirAlertas();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void iniciar() {
        if (ativo) {
            Thread.ofPlatform().name("alertas-do-monitoramento").daemon().start(this::acompanharSempre);
        }
    }

    private void acompanharSempre() {
        while (!encerrando) {
            chamada = Context.current().withCancellation();
            try {
                chamada.run(this::acompanharUmaVez);
            } catch (StatusRuntimeException e) {
                if (encerrando) {
                    return;
                }
                Duration pausa = espera.proxima();
                log.warn("fluxo de alertas caiu ({}), reabrindo em {} s", e.getStatus().getCode(), pausa.toSeconds());
                dormir(pausa);
            }
        }
    }

    private void acompanharUmaVez() {
        Iterator<Alerta> alertas = monitoramento.acompanharAlertas(FiltroAlertas.getDefaultInstance());
        while (alertas.hasNext()) {
            espera.zerar();
            repassar(alertas.next());
        }
    }

    /** AVISO_JORNADA and LIMITE_JORNADA, when raised, go to the app of the vehicle's driver. */
    void repassar(Alerta alerta) {
        boolean deJornada = alerta.getTipo() == TipoAlerta.AVISO_JORNADA || alerta.getTipo() == TipoAlerta.LIMITE_JORNADA;
        if (!deJornada || alerta.getStatus() != StatusAlerta.ABERTO) {
            return;
        }
        sessoes.doVeiculo(alerta.getVeiculoId()).ifPresent(sessao -> sessao.enviar(MensagemCentral.newBuilder()
                .setAvisoJornada(AvisoJornada.newBuilder().setRestanteS(alerta.getRestanteJornadaS()))
                .build()));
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
    void encerrar() {
        encerrando = true;
        Context.CancellableContext atual = chamada;
        if (atual != null) {
            atual.cancel(null);
        }
        canal.shutdownNow();
    }
}
