package br.pucminas.rotaviva.simulador;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import br.pucminas.rotaviva.telemetria.v1.Posicao;
import br.pucminas.rotaviva.telemetria.v1.ResumoEnvio;
import br.pucminas.rotaviva.telemetria.v1.TelemetriaGrpc;
import io.grpc.ManagedChannel;
import io.grpc.Server;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.stub.StreamObserver;

/** The tracker's buffer: nothing lost while without signal, unconfirmed positions sent again (section 16.4). */
class RastreadorTest {

    private static final Instant SAIDA = Instant.parse("2027-03-15T09:00:00Z");

    @TempDir
    Path controle;

    private final TelemetriaFalsa telemetria = new TelemetriaFalsa();
    private final RelogioManual relogio = new RelogioManual();
    private Server servidor;
    private ManagedChannel canal;
    private Rastreador rastreador;

    @BeforeEach
    void subir() throws IOException {
        String nome = InProcessServerBuilder.generateName();
        servidor = InProcessServerBuilder.forName(nome).directExecutor().addService(telemetria).build().start();
        canal = InProcessChannelBuilder.forName(nome).directExecutor().build();
        PropriedadesSimulador propriedades = new PropriedadesSimulador("in-process", 0, Duration.ofSeconds(10),
                controle, controle, "", "", controle, 3, 2000);
        rastreador = new Rastreador(new Caminhao(1042, Rota.CONTAGEM_A_VITORIA, 0, true),
                TelemetriaGrpc.newStub(canal), new Controles(propriedades, relogio), propriedades, relogio);
    }

    @AfterEach
    void descer() {
        canal.shutdownNow();
        servidor.shutdownNow();
    }

    @Test
    void comSinalEnviaEmLotes() {
        passos(6);

        assertThat(telemetria.resumos).extracting(ResumoEnvio::getRecebidas).containsExactly(3, 3);
        assertThat(telemetria.unicas).hasSize(6);
    }

    @Test
    void semSinalGuardaEDepoisMandaTudoNumaChamadaSoComAsRepetidas() throws IOException {
        passos(2);
        Files.writeString(controle.resolve("1042.sem-sinal"), String.valueOf(relogio.instant().plusSeconds(65)
                .getEpochSecond()));

        passos(6);
        assertThat(rastreador.guardadas()).isEqualTo(8);
        assertThat(telemetria.resumos).isEmpty();

        passos(1);
        assertThat(telemetria.resumos).singleElement().satisfies(resumo -> {
            assertThat(resumo.getRecebidas()).isEqualTo(9);
            assertThat(resumo.getDuplicadas()).isEqualTo(2);
        });
        assertThat(telemetria.unicas).hasSize(9);
        assertThat(rastreador.guardadas()).isZero();
    }

    @Test
    void depoisDoSemSinalOAcumuladoVaiSozinhoMesmoMenorQueOLote() throws IOException {
        PropriedadesSimulador lotesGrandes = new PropriedadesSimulador("in-process", 0, Duration.ofSeconds(10),
                controle, controle, "", "", controle, 30, 2000);
        rastreador = new Rastreador(new Caminhao(1042, Rota.CONTAGEM_A_VITORIA, 0, true),
                TelemetriaGrpc.newStub(canal), new Controles(lotesGrandes, relogio), lotesGrandes, relogio);
        Files.writeString(controle.resolve("1042.sem-sinal"), String.valueOf(relogio.instant().plusSeconds(45)
                .getEpochSecond()));

        passos(5);

        assertThat(telemetria.resumos).singleElement()
                .satisfies(resumo -> assertThat(resumo.getRecebidas()).isEqualTo(5));
    }

    @Test
    void desviadoSaiDaRota() throws IOException {
        Files.writeString(controle.resolve("1042.desvio"), String.valueOf(relogio.instant().plusSeconds(600)
                .getEpochSecond()));

        passos(3);

        assertThat(telemetria.posicoes.getFirst().getLatitudeE6()).isGreaterThan(-19_932_100 + 20_000);
    }

    private void passos(int quantidade) {
        for (int i = 0; i < quantidade; i++) {
            relogio.avancar(Duration.ofSeconds(10));
            rastreador.passo();
        }
    }

    private static final class TelemetriaFalsa extends TelemetriaGrpc.TelemetriaImplBase {

        final List<Posicao> posicoes = new CopyOnWriteArrayList<>();
        final Set<Long> unicas = ConcurrentHashMap.newKeySet();
        final List<ResumoEnvio> resumos = new CopyOnWriteArrayList<>();

        @Override
        public StreamObserver<Posicao> enviarPosicoes(StreamObserver<ResumoEnvio> resposta) {
            return new StreamObserver<>() {
                int recebidas;
                int duplicadas;

                @Override
                public void onNext(Posicao posicao) {
                    posicoes.add(posicao);
                    recebidas++;
                    if (!unicas.add(posicao.getInstanteMs())) {
                        duplicadas++;
                    }
                }

                @Override
                public void onError(Throwable erro) {
                }

                @Override
                public void onCompleted() {
                    ResumoEnvio resumo = ResumoEnvio.newBuilder().setRecebidas(recebidas)
                            .setAceitas(recebidas - duplicadas).setDuplicadas(duplicadas).build();
                    resumos.add(resumo);
                    resposta.onNext(resumo);
                    resposta.onCompleted();
                }
            };
        }
    }

    private static final class RelogioManual extends Clock {

        private Instant agora = SAIDA;

        void avancar(Duration quanto) {
            agora = agora.plus(quanto);
        }

        @Override
        public Instant instant() {
            return agora;
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zona) {
            return this;
        }
    }
}
