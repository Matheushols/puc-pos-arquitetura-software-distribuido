package br.pucminas.rotaviva.simulador;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import br.pucminas.rotaviva.telemetria.v1.TelemetriaGrpc;
import io.grpc.ManagedChannel;
import jakarta.annotation.PreDestroy;

/**
 * Truck 1042 leaves the distribution center in Contagem; the others are spread along the route, half of
 * them going and half coming back. Each tracker has its own certificate and its own connection.
 */
@Component
class Frota implements ApplicationRunner {

    static final int CAMINHAO_DO_EXEMPLO = 1042;
    private static final Logger log = LoggerFactory.getLogger(Frota.class);

    private final PropriedadesSimulador propriedades;
    private final Controles controles;
    private final Clock relogio;
    private final List<ManagedChannel> canais = new ArrayList<>();
    private final List<Rastreador> rastreadores = new ArrayList<>();

    Frota(PropriedadesSimulador propriedades, Controles controles, Clock relogio) {
        this.propriedades = propriedades;
        this.controles = controles;
        this.relogio = relogio;
    }

    @Override
    public void run(ApplicationArguments argumentos) {
        Rota rota = Rota.CONTAGEM_A_VITORIA;
        iniciar(new Caminhao(CAMINHAO_DO_EXEMPLO, rota, 0, true));
        for (int i = 1; i <= propriedades.caminhoes(); i++) {
            double inicio = rota.comprimentoM() * i / (propriedades.caminhoes() + 1);
            iniciar(new Caminhao(1000 + i, rota, inicio, i % 2 == 0));
        }
        log.info("{} caminhoes enviando posicoes para {} a cada {} s", rastreadores.size(), propriedades.alvo(),
                propriedades.intervalo().toSeconds());
    }

    private void iniciar(Caminhao caminhao) {
        ManagedChannel canal = Canais.comCertificado(propriedades.alvo(),
                propriedades.certificados().resolve(String.valueOf(caminhao.veiculoId())), propriedades.ca(), null);
        canais.add(canal);
        Rastreador rastreador = new Rastreador(caminhao, TelemetriaGrpc.newStub(canal), controles, propriedades,
                relogio);
        rastreadores.add(rastreador);
        long espalhar = ThreadLocalRandom.current().nextLong(propriedades.intervalo().toMillis());
        Thread.ofPlatform().name("rastreador-" + caminhao.veiculoId()).start(() -> {
            try {
                Thread.sleep(espalhar);
            } catch (InterruptedException e) {
                return;
            }
            rastreador.run();
        });
    }

    @PreDestroy
    void parar() {
        rastreadores.forEach(Rastreador::parar);
        canais.forEach(ManagedChannel::shutdownNow);
    }
}
