package br.pucminas.rotaviva.ingestao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import com.google.rpc.BadRequest;

import br.pucminas.rotaviva.plataforma.teste.Cabecalhos;
import br.pucminas.rotaviva.telemetria.v1.Posicao;
import br.pucminas.rotaviva.telemetria.v1.ResumoEnvio;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.protobuf.StatusProto;
import io.grpc.stub.StreamObserver;

/** EnviarPosicoes, client streaming (RF01, RF02, RN02 to RN04, sections 16.4 and 17). */
class EnvioDePosicoesIT extends TesteDaIngestao {

    /** The rate bucket lives as long as the shared Spring context: no other test uses this truck. */
    private static final int VEICULO_SO_DESTE_TESTE = 1020;

    @Test
    void mesmaPosicaoDuasVezesEGuardadaUmaVez() throws Exception {
        // T02
        Posicao umaPosicao = posicao(CAMINHAO, SAIDA_DE_CONTAGEM);

        ResumoEnvio resumo = enviarComoRastreador(CAMINHAO, List.of(umaPosicao, umaPosicao));

        assertThat(resumo.getRecebidas()).isEqualTo(2);
        assertThat(resumo.getAceitas()).isEqualTo(1);
        assertThat(resumo.getDuplicadas()).isEqualTo(1);
        assertThat(posicoesGuardadas(CAMINHAO)).isEqualTo(1);
    }

    @Test
    void dozeMinutosSemSinalNaSerra() throws Exception {
        // T03 and section 16.4: the stream drops after 09:10:10 arrived, but before the tracker got any summary.
        Instant ultimaEntregue = Instant.parse("2027-03-15T09:10:00-03:00");
        Instant chegouSemConfirmacao = ultimaEntregue.plusSeconds(10);
        RELOGIO.definir(chegouSemConfirmacao);
        CompletableFuture<ResumoEnvio> nuncaChega = new CompletableFuture<>();
        StreamObserver<Posicao> antesDaSerra = telemetria(Cabecalhos.daBorda("veiculo-1042"))
                .enviarPosicoes(paraFuturo(nuncaChega));
        antesDaSerra.onNext(posicao(CAMINHAO, ultimaEntregue));
        antesDaSerra.onNext(posicao(CAMINHAO, chegouSemConfirmacao));
        esperarGuardadas(2);
        antesDaSerra.onError(Status.UNAVAILABLE.withDescription("sem sinal").asRuntimeException());

        RELOGIO.definir(Instant.parse("2027-03-15T09:22:05-03:00"));
        List<Posicao> guardadasNoRastreador = IntStream.rangeClosed(1, 72)
                .mapToObj(n -> posicao(CAMINHAO, ultimaEntregue.plusSeconds(10L * n)))
                .toList();
        ResumoEnvio resumo = enviarComoRastreador(CAMINHAO, guardadasNoRastreador);

        assertThat(resumo).isEqualTo(ResumoEnvio.newBuilder()
                .setRecebidas(72).setAceitas(71).setDuplicadas(1).setUltimoInstanteMs(1_805_113_320_000L).build());
        assertThat(posicoesGuardadas(CAMINHAO)).isEqualTo(73);
    }

    @Test
    void latitudeImpossivelDizOCampo() {
        // T04
        Posicao latitude95 = posicao(CAMINHAO, SAIDA_DE_CONTAGEM).toBuilder().setLatitudeE6(95_000_000).build();

        assertThatThrownBy(() -> enviarComoRastreador(CAMINHAO, List.of(latitude95)))
                .isInstanceOf(ExecutionException.class)
                .cause()
                .isInstanceOfSatisfying(StatusRuntimeException.class, erro -> {
                    assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
                    assertThat(violacao(erro).getField()).isEqualTo("latitude_e6");
                });
        assertThat(posicoesGuardadas(CAMINHAO)).isZero();
    }

    @Test
    void posicoesAceitasAntesDoErroFicamGuardadas() {
        Posicao valida = posicao(CAMINHAO, SAIDA_DE_CONTAGEM);
        Posicao invalida = posicao(CAMINHAO, SAIDA_DE_CONTAGEM.plusSeconds(10)).toBuilder().setRumoGraus(400).build();

        assertThatThrownBy(() -> enviarComoRastreador(CAMINHAO, List.of(valida, invalida)))
                .hasCauseInstanceOf(StatusRuntimeException.class);
        assertThat(posicoesGuardadas(CAMINHAO)).isEqualTo(1);
    }

    @Test
    void rastreadorNaoEnviaPosicaoDeOutroVeiculo() {
        // T05: BOLA
        assertThatThrownBy(() -> enviarComoRastreador(CAMINHAO, List.of(posicao(1043, SAIDA_DE_CONTAGEM))))
                .cause()
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.PERMISSION_DENIED));
        assertThat(posicoesGuardadas(1043)).isZero();
    }

    @Test
    void semCertificadoDeRastreadorNinguemEnviaPosicoes() {
        Cabecalhos operadoraPeloPainel = Cabecalhos.daBorda("painel-central").token("token-paula");

        assertThatThrownBy(() -> enviar(operadoraPeloPainel, List.of(posicao(CAMINHAO, SAIDA_DE_CONTAGEM))))
                .cause()
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.PERMISSION_DENIED));
    }

    @Test
    void posicaoComVinteECincoHorasDeAtrasoEGuardada() throws Exception {
        // T13, Ingestao side: stored in the history; Monitoramento does not alert on it (RN04).
        RELOGIO.definir(SAIDA_DE_CONTAGEM.plus(Duration.ofHours(25)));

        ResumoEnvio resumo = enviarComoRastreador(CAMINHAO, List.of(posicao(CAMINHAO, SAIDA_DE_CONTAGEM)));

        assertThat(resumo.getAceitas()).isEqualTo(1);
    }

    @Test
    void posicaoNoFuturoEInvalida() {
        Posicao adiantada = posicao(CAMINHAO, SAIDA_DE_CONTAGEM.plus(Duration.ofHours(1)));

        assertThatThrownBy(() -> enviarComoRastreador(CAMINHAO, List.of(adiantada)))
                .cause()
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        erro -> assertThat(violacao(erro).getField()).isEqualTo("instante_ms"));
    }

    @Test
    void loteDeDuasMilPosicoesPassaMasUmLacoNao() throws Exception {
        // RN03 allows 2,000 stored positions at once; the 2,001st within the same second is a tracker in a loop.
        List<Posicao> lote = new ArrayList<>();
        for (int n = 0; n < 2_001; n++) {
            lote.add(posicao(VEICULO_SO_DESTE_TESTE, SAIDA_DE_CONTAGEM.minusSeconds(30_000).plusSeconds(10L * n)));
        }

        assertThatThrownBy(() -> enviarComoRastreador(VEICULO_SO_DESTE_TESTE, lote))
                .cause()
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.RESOURCE_EXHAUSTED));
        assertThat(posicoesGuardadas(VEICULO_SO_DESTE_TESTE)).isEqualTo(2_000);
    }

    private void esperarGuardadas(long quantidade) {
        org.awaitility.Awaitility.await().atMost(5, TimeUnit.SECONDS)
                .until(() -> posicoesGuardadas(CAMINHAO) == quantidade);
    }

    private static BadRequest.FieldViolation violacao(StatusRuntimeException erro) {
        try {
            return StatusProto.fromThrowable(erro).getDetails(0).unpack(BadRequest.class).getFieldViolations(0);
        } catch (com.google.protobuf.InvalidProtocolBufferException e) {
            throw new AssertionError(e);
        }
    }
}
