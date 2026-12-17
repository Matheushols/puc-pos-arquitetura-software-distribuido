package br.pucminas.rotaviva.simulador;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

import io.grpc.ChannelCredentials;
import io.grpc.Grpc;
import io.grpc.ManagedChannel;
import io.grpc.TlsChannelCredentials;

/** Mutual TLS to the edge: each tracker and the app present their own certificate (section 18). */
final class Canais {

    private Canais() {
    }

    static ManagedChannel comCertificado(String alvo, Path certificadoSemExtensao, Path ca, Duration keepalive) {
        Path pasta = certificadoSemExtensao.getParent();
        String nome = certificadoSemExtensao.getFileName().toString();
        try {
            ChannelCredentials credenciais = TlsChannelCredentials.newBuilder()
                    .keyManager(pasta.resolve(nome + ".crt").toFile(), pasta.resolve(nome + ".key").toFile())
                    .trustManager(ca.toFile())
                    .build();
            var construtor = Grpc.newChannelBuilder(alvo, credenciais);
            if (keepalive != null) {
                construtor.keepAliveTime(keepalive.toSeconds(), TimeUnit.SECONDS);
            }
            return construtor.build();
        } catch (IOException e) {
            throw new UncheckedIOException("certificado " + certificadoSemExtensao + " ilegivel", e);
        }
    }
}
