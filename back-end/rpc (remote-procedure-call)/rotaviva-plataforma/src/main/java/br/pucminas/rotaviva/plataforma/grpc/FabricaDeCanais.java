package br.pucminas.rotaviva.plataforma.grpc;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import br.pucminas.rotaviva.plataforma.rastreamento.PropagadorDeRastreamento;
import io.grpc.ChannelCredentials;
import io.grpc.Grpc;
import io.grpc.InsecureChannelCredentials;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.MethodDescriptor;
import io.grpc.TlsChannelCredentials;
import io.grpc.inprocess.InProcessChannelBuilder;

/**
 * Builds the channels a service uses to call another one (sections 10.3 and 10.5): client-side
 * round_robin, retries only for the calls that are safe to repeat, keepalive for long streams,
 * the service certificate for mutual TLS and the trace context propagated.
 */
public class FabricaDeCanais {

    /** Targets with this prefix use an in-process channel (tests). */
    public static final String EM_PROCESSO = "in-process:";

    private final PropriedadesGrpc propriedades;

    public FabricaDeCanais(PropriedadesGrpc propriedades) {
        this.propriedades = propriedades;
    }

    /**
     * @param alvo           a gRPC target such as {@code dns:///ingestao:9090}, or {@code in-process:name}
     * @param seguroRepetir  unary methods that may be retried automatically on UNAVAILABLE
     */
    public ManagedChannel criar(String alvo, List<MethodDescriptor<?, ?>> seguroRepetir) {
        ManagedChannelBuilder<?> construtor = alvo.startsWith(EM_PROCESSO)
                ? InProcessChannelBuilder.forName(alvo.substring(EM_PROCESSO.length()))
                : Grpc.newChannelBuilder(alvo, credenciais())
                        .keepAliveTime(propriedades.keepalive().toSeconds(), TimeUnit.SECONDS)
                        .keepAliveWithoutCalls(true);
        return construtor
                .defaultServiceConfig(configuracaoDoServico(seguroRepetir))
                .enableRetry()
                .intercept(new PropagadorDeRastreamento())
                .build();
    }

    /** The service config of section 10.3, with round_robin across the resolved instances. */
    static Map<String, Object> configuracaoDoServico(List<MethodDescriptor<?, ?>> seguroRepetir) {
        Map<String, Object> configuracao = new LinkedHashMap<>();
        configuracao.put("loadBalancingConfig", List.of(Map.of("round_robin", Map.of())));
        if (!seguroRepetir.isEmpty()) {
            List<Map<String, Object>> nomes = seguroRepetir.stream()
                    .map(metodo -> Map.<String, Object>of(
                            "service", metodo.getServiceName(),
                            "method", metodo.getBareMethodName()))
                    .toList();
            configuracao.put("methodConfig", List.of(Map.of(
                    "name", nomes,
                    "retryPolicy", Map.of(
                            "maxAttempts", 3.0,
                            "initialBackoff", "0.1s",
                            "maxBackoff", "1s",
                            "backoffMultiplier", 2.0,
                            "retryableStatusCodes", List.of("UNAVAILABLE")))));
        }
        return configuracao;
    }

    private ChannelCredentials credenciais() {
        PropriedadesGrpc.Tls tls = propriedades.tls();
        if (!tls.ativo()) {
            return InsecureChannelCredentials.create();
        }
        try {
            return TlsChannelCredentials.newBuilder()
                    .keyManager(new File(tls.certificado()), new File(tls.chave()))
                    .trustManager(new File(tls.ca()))
                    .build();
        } catch (IOException e) {
            throw new UncheckedIOException("certificados do servico ilegiveis", e);
        }
    }
}
