package br.pucminas.rotaviva.plataforma;

import java.util.concurrent.atomic.AtomicInteger;

import br.pucminas.rotaviva.plataforma.erros.ErroRpc;
import br.pucminas.rotaviva.plataforma.seguranca.Chamador;
import br.pucminas.rotaviva.telemetria.v1.EstadoVeiculo;
import br.pucminas.rotaviva.telemetria.v1.PedidoTrajeto;
import br.pucminas.rotaviva.telemetria.v1.PedidoVeiculo;
import br.pucminas.rotaviva.telemetria.v1.TelemetriaGrpc;
import br.pucminas.rotaviva.telemetria.v1.Trajeto;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;

/** Test service: describes who called, fails on demand and counts attempts. */
public class TelemetriaQueDescreveOChamador extends TelemetriaGrpc.TelemetriaImplBase {

    public final AtomicInteger tentativas = new AtomicInteger();
    public volatile int falhasAntesDeResponder;

    @Override
    public void consultarVeiculo(PedidoVeiculo pedido, StreamObserver<EstadoVeiculo> resposta) {
        tentativas.incrementAndGet();
        if (falhasAntesDeResponder > 0) {
            falhasAntesDeResponder--;
            throw Status.UNAVAILABLE.withDescription("instancia reiniciando").asRuntimeException();
        }
        switch (pedido.getVeiculoId()) {
            case 95 -> throw ErroRpc.argumentoInvalido("latitude_e6", "fora de -90 a 90 graus");
            case 500 -> throw new IllegalStateException("detalhe interno que nao vaza");
            default -> {
            }
        }
        Chamador chamador = Chamador.atual();
        resposta.onNext(EstadoVeiculo.newBuilder()
                .setVeiculoId(pedido.getVeiculoId())
                .setDescricao("interno=" + chamador.interno() + " certificado=" + chamador.certificado()
                        + " papel=" + chamador.papel() + " sujeito=" + chamador.sujeito())
                .build());
        resposta.onCompleted();
    }

    @Override
    public void consultarTrajeto(PedidoTrajeto pedido, StreamObserver<Trajeto> resposta) {
        tentativas.incrementAndGet();
        throw Status.UNAVAILABLE.withDescription("sempre fora").asRuntimeException();
    }
}
