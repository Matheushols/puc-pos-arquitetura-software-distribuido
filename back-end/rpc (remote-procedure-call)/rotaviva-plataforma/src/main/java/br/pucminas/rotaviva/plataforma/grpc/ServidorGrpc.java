package br.pucminas.rotaviva.plataforma.grpc;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;

import io.grpc.BindableService;
import io.grpc.InsecureServerCredentials;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.ServerCredentials;
import io.grpc.ServerInterceptor;
import io.grpc.TlsServerCredentials;
import io.grpc.health.v1.HealthCheckResponse.ServingStatus;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder;
import io.grpc.protobuf.services.HealthStatusManager;
import io.grpc.protobuf.services.ProtoReflectionServiceV1;

/** The service's gRPC server, started and stopped with the Spring context. */
public class ServidorGrpc implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(ServidorGrpc.class);
    private static final long ESPERA_NO_DESLIGAMENTO_S = 10;

    private final PropriedadesGrpc propriedades;
    private final List<BindableService> servicos;
    private final List<ServerInterceptor> interceptadoresDeFora;
    private final HealthStatusManager saude;
    private volatile Server servidor;

    /**
     * @param interceptadoresDeFora interceptors in the order a call goes through them, the first one outermost
     */
    public ServidorGrpc(PropriedadesGrpc propriedades, List<BindableService> servicos,
            List<ServerInterceptor> interceptadoresDeFora, HealthStatusManager saude) {
        this.propriedades = propriedades;
        this.servicos = servicos;
        this.interceptadoresDeFora = interceptadoresDeFora;
        this.saude = saude;
    }

    @Override
    public void start() {
        ServerBuilder<?> construtor = propriedades.emProcessoAtivo()
                ? InProcessServerBuilder.forName(propriedades.emProcesso())
                : servidorDeRede();
        construtor.maxInboundMessageSize((int) propriedades.tamanhoMaximoMensagem().toBytes());
        servicos.forEach(construtor::addService);
        construtor.addService(saude.getHealthService());
        if (propriedades.reflexao()) {
            construtor.addService(ProtoReflectionServiceV1.newInstance());
        }
        // ServerBuilder runs the last interceptor added first.
        interceptadoresDeFora.reversed().forEach(construtor::intercept);
        try {
            servidor = construtor.build().start();
        } catch (IOException e) {
            throw new UncheckedIOException("servidor gRPC nao subiu", e);
        }
        saude.setStatus("", ServingStatus.SERVING);
        log.info("servidor gRPC no ar: {} com {} servicos, tls={}", endereco(), servicos.size(),
                propriedades.tls().ativo());
    }

    private ServerBuilder<?> servidorDeRede() {
        return NettyServerBuilder.forPort(propriedades.porta(), credenciais())
                .permitKeepAliveTime(propriedades.keepalive().toSeconds() / 2, TimeUnit.SECONDS)
                .permitKeepAliveWithoutCalls(true)
                .keepAliveTime(propriedades.keepalive().toSeconds(), TimeUnit.SECONDS)
                .maxConnectionAge(propriedades.idadeMaximaConexao().toSeconds(), TimeUnit.SECONDS)
                .maxConnectionAgeGrace(propriedades.toleranciaIdadeConexao().toSeconds(), TimeUnit.SECONDS);
    }

    private ServerCredentials credenciais() {
        PropriedadesGrpc.Tls tls = propriedades.tls();
        if (!tls.ativo()) {
            return InsecureServerCredentials.create();
        }
        try {
            return TlsServerCredentials.newBuilder()
                    .keyManager(new File(tls.certificado()), new File(tls.chave()))
                    .trustManager(new File(tls.ca()))
                    .clientAuth(TlsServerCredentials.ClientAuth.REQUIRE)
                    .build();
        } catch (IOException e) {
            throw new UncheckedIOException("certificados do servico ilegiveis", e);
        }
    }

    @Override
    public void stop() {
        Server atual = servidor;
        if (atual == null) {
            return;
        }
        saude.enterTerminalState();
        atual.shutdown();
        try {
            if (!atual.awaitTermination(ESPERA_NO_DESLIGAMENTO_S, TimeUnit.SECONDS)) {
                atual.shutdownNow();
            }
        } catch (InterruptedException e) {
            atual.shutdownNow();
            Thread.currentThread().interrupt();
        }
        servidor = null;
    }

    @Override
    public boolean isRunning() {
        Server atual = servidor;
        return atual != null && !atual.isShutdown();
    }

    /** Port actually bound (useful with port 0); -1 for in-process servers. */
    public int porta() {
        return servidor == null ? -1 : servidor.getPort();
    }

    private String endereco() {
        return propriedades.emProcessoAtivo() ? "em processo " + propriedades.emProcesso() : "porta " + porta();
    }
}
