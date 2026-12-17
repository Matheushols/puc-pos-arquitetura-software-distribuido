package br.pucminas.rotaviva.simulador;

import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import br.pucminas.rotaviva.central.v1.CentralGrpc;
import br.pucminas.rotaviva.central.v1.Confirmacao;
import br.pucminas.rotaviva.central.v1.Identificacao;
import br.pucminas.rotaviva.central.v1.MensagemCentral;
import br.pucminas.rotaviva.central.v1.MensagemMotorista;
import io.grpc.ManagedChannel;
import io.grpc.Metadata;
import io.grpc.stub.MetadataUtils;
import io.grpc.stub.StreamObserver;
import jakarta.annotation.PreDestroy;

/**
 * Sergio's app on truck 1042 (section 16.6): keeps the Canal open, shows what the center sends and
 * confirms each order a few seconds after it arrives, as a driver would.
 */
@Component
class AppDoMotorista {

    private static final Logger log = LoggerFactory.getLogger(AppDoMotorista.class);
    private static final Duration TEMPO_PARA_LER = Duration.ofSeconds(3);
    private static final Duration RECONEXAO = Duration.ofSeconds(5);
    private static final Metadata.Key<String> AUTORIZACAO =
            Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER);

    private final PropriedadesSimulador propriedades;
    private final ScheduledExecutorService agenda = Executors.newSingleThreadScheduledExecutor();
    private ManagedChannel canal;
    private volatile boolean parar;

    AppDoMotorista(PropriedadesSimulador propriedades) {
        this.propriedades = propriedades;
    }

    @EventListener(ApplicationReadyEvent.class)
    void iniciar() {
        if (propriedades.tokenApp() == null || propriedades.tokenApp().isBlank()) {
            log.info("app do motorista desligado: TOKEN_APP vazio");
            return;
        }
        canal = Canais.comCertificado(propriedades.alvo(), Path.of(propriedades.certificadoApp()), propriedades.ca(),
                Duration.ofMinutes(1));
        Thread.ofPlatform().name("app-motorista").start(this::manterCanal);
    }

    private void manterCanal() {
        Metadata cabecalhos = new Metadata();
        cabecalhos.put(AUTORIZACAO, "Bearer " + propriedades.tokenApp());
        var central = CentralGrpc.newStub(canal).withInterceptors(MetadataUtils.newAttachHeadersInterceptor(cabecalhos));
        while (!parar) {
            Conversa conversa = new Conversa();
            conversa.envio = central.canal(conversa);
            conversa.mandar(MensagemMotorista.newBuilder()
                    .setIdentificacao(Identificacao.newBuilder().setVeiculoId(Frota.CAMINHAO_DO_EXEMPLO)).build());
            log.info("app: canal aberto para o veiculo {}", Frota.CAMINHAO_DO_EXEMPLO);
            conversa.fim.join();
            if (!parar) {
                dormir();
            }
        }
    }

    /** One open Canal: the app reads what the center sends and answers on the same call. */
    private final class Conversa implements StreamObserver<MensagemCentral> {

        private final CompletableFuture<Void> fim = new CompletableFuture<>();
        private StreamObserver<MensagemMotorista> envio;

        synchronized void mandar(MensagemMotorista mensagem) {
            if (!fim.isDone()) {
                envio.onNext(mensagem);
            }
        }

        @Override
        public void onNext(MensagemCentral mensagem) {
            switch (mensagem.getConteudoCase()) {
                case ORDEM -> {
                    var ordem = mensagem.getOrdem();
                    log.info("app: ordem {} ({}, tentativa {}): {}", ordem.getId(), ordem.getTipo(),
                            ordem.getTentativa(), ordem.getInstrucao());
                    agenda.schedule(() -> {
                        mandar(MensagemMotorista.newBuilder()
                                .setConfirmacao(Confirmacao.newBuilder().setOrdemId(ordem.getId())).build());
                        log.info("app: ordem {} confirmada", ordem.getId());
                    }, TEMPO_PARA_LER.toMillis(), TimeUnit.MILLISECONDS);
                }
                case AVISO_JORNADA -> log.info("app: faltam {} minutos para o limite de direcao continua",
                        mensagem.getAvisoJornada().getRestanteS() / 60);
                case TEXTO -> log.info("app: mensagem da central: {}", mensagem.getTexto().getTexto());
                case CONTEUDO_NOT_SET -> {
                }
            }
        }

        @Override
        public void onError(Throwable erro) {
            log.warn("app: canal caiu ({}), reconectando em {} s", erro.getMessage(), RECONEXAO.toSeconds());
            fim.complete(null);
        }

        @Override
        public void onCompleted() {
            log.info("app: canal encerrado pela central");
            fim.complete(null);
        }
    }

    private void dormir() {
        try {
            Thread.sleep(RECONEXAO);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            parar = true;
        }
    }

    @PreDestroy
    void parar() {
        parar = true;
        agenda.shutdownNow();
        if (canal != null) {
            canal.shutdownNow();
        }
    }
}
