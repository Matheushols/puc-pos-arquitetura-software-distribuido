package br.pucminas.rotaviva.plataforma.grpc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.util.unit.DataSize;

import com.google.rpc.BadRequest;

import br.pucminas.rotaviva.plataforma.TelemetriaQueDescreveOChamador;
import br.pucminas.rotaviva.plataforma.erros.TradutorDeExcecoes;
import br.pucminas.rotaviva.plataforma.rastreamento.InterceptorDeRastreamento;
import br.pucminas.rotaviva.plataforma.seguranca.InterceptorDeIdentidade;
import br.pucminas.rotaviva.plataforma.seguranca.TabelaDeTokens;
import br.pucminas.rotaviva.telemetria.v1.PedidoTrajeto;
import br.pucminas.rotaviva.telemetria.v1.PedidoVeiculo;
import br.pucminas.rotaviva.telemetria.v1.TelemetriaGrpc;
import io.grpc.ManagedChannel;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.protobuf.StatusProto;
import io.grpc.protobuf.services.HealthStatusManager;

/** The server and channel factory in-process: rich errors (10.2) and retries only where safe (10.3). */
class PlataformaEmProcessoTest {

    private final TelemetriaQueDescreveOChamador servico = new TelemetriaQueDescreveOChamador();
    private ServidorGrpc servidor;
    private ManagedChannel canal;
    private TelemetriaGrpc.TelemetriaBlockingStub telemetria;

    @BeforeEach
    void subir() {
        String nome = "plataforma-" + UUID.randomUUID();
        PropriedadesGrpc propriedades = new PropriedadesGrpc(0, nome, false, DataSize.ofKilobytes(4),
                Duration.ofMinutes(30), Duration.ofSeconds(30), Duration.ofSeconds(30),
                new PropriedadesGrpc.Tls(false, null, null, null));
        servidor = new ServidorGrpc(propriedades, List.of(servico),
                List.of(new InterceptorDeRastreamento(),
                        new InterceptorDeIdentidade(false, List.of(), TabelaDeTokens.ler("")),
                        new TradutorDeExcecoes()),
                new HealthStatusManager());
        servidor.start();
        canal = new FabricaDeCanais(propriedades).criar(FabricaDeCanais.EM_PROCESSO + nome,
                List.of(TelemetriaGrpc.getConsultarVeiculoMethod()));
        telemetria = TelemetriaGrpc.newBlockingStub(canal).withDeadlineAfter(5, TimeUnit.SECONDS);
    }

    @AfterEach
    void derrubar() {
        canal.shutdownNow();
        servidor.stop();
    }

    @Test
    void argumentoInvalidoDizQualCampo() {
        assertThatThrownBy(() -> telemetria.consultarVeiculo(PedidoVeiculo.newBuilder().setVeiculoId(95).build()))
                .isInstanceOfSatisfying(StatusRuntimeException.class, erro -> {
                    assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
                    BadRequest detalhe = detalhe(erro);
                    assertThat(detalhe.getFieldViolations(0).getField()).isEqualTo("latitude_e6");
                });
    }

    @Test
    void erroInesperadoViraInternalSemVazarDetalhe() {
        assertThatThrownBy(() -> telemetria.consultarVeiculo(PedidoVeiculo.newBuilder().setVeiculoId(500).build()))
                .isInstanceOfSatisfying(StatusRuntimeException.class, erro -> {
                    assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.INTERNAL);
                    assertThat(erro.getStatus().getDescription()).isEqualTo("erro inesperado");
                });
    }

    @Test
    void chamadaSeguraETentadaDeNovoQuandoOServicoEstaIndisponivel() {
        servico.falhasAntesDeResponder = 2;

        var estado = telemetria.consultarVeiculo(PedidoVeiculo.newBuilder().setVeiculoId(1042).build());

        assertThat(estado.getVeiculoId()).isEqualTo(1042);
        assertThat(servico.tentativas).hasValue(3);
    }

    @Test
    void noMaximoTresTentativas() {
        servico.falhasAntesDeResponder = 5;

        assertThatThrownBy(() -> telemetria.consultarVeiculo(PedidoVeiculo.newBuilder().setVeiculoId(1042).build()))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.UNAVAILABLE));
        assertThat(servico.tentativas).hasValue(3);
    }

    @Test
    void chamadaForaDaPoliticaNaoETentadaDeNovo() {
        assertThatThrownBy(() -> telemetria.consultarTrajeto(PedidoTrajeto.newBuilder().setVeiculoId(1042).build()))
                .isInstanceOf(StatusRuntimeException.class);
        assertThat(servico.tentativas).hasValue(1);
    }

    @Test
    void semTlsOParEConfiavelESemBordaEInterno() {
        var estado = telemetria.consultarVeiculo(PedidoVeiculo.newBuilder().setVeiculoId(1042).build());

        assertThat(estado.getDescricao()).contains("interno=true");
    }

    private static BadRequest detalhe(StatusRuntimeException erro) {
        try {
            return StatusProto.fromThrowable(erro).getDetails(0).unpack(BadRequest.class);
        } catch (com.google.protobuf.InvalidProtocolBufferException e) {
            throw new AssertionError(e);
        }
    }
}
