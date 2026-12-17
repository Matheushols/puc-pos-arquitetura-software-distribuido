package br.pucminas.rotaviva.monitoramento;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

import br.pucminas.rotaviva.telemetria.v1.EstadoVeiculo;
import br.pucminas.rotaviva.telemetria.v1.PedidoFrota;
import br.pucminas.rotaviva.telemetria.v1.PedidoVeiculo;
import br.pucminas.rotaviva.telemetria.v1.Posicao;
import br.pucminas.rotaviva.telemetria.v1.TelemetriaGrpc;
import io.grpc.Context;
import io.grpc.Server;
import io.grpc.Status;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.stub.ServerCallStreamObserver;
import io.grpc.stub.StreamObserver;

/** Stands in for Ingestao: the fleet register and the fleet stream, driven by the test. */
public final class IngestaoFalsa extends TelemetriaGrpc.TelemetriaImplBase {

    public static final String NOME = "ingestao-falsa";

    public final Map<Integer, Long> motoristas = new ConcurrentHashMap<>(Map.of(1042, 42L, 1001, 1L));
    public final List<Long> pedidosDaFrota = new CopyOnWriteArrayList<>();
    public final AtomicBoolean consultaCancelada = new AtomicBoolean();
    public volatile Duration demoraNaConsulta = Duration.ZERO;
    private volatile ServerCallStreamObserver<Posicao> fluxoDaFrota;

    public static IngestaoFalsa subir() {
        IngestaoFalsa falsa = new IngestaoFalsa();
        try {
            Server servidor = InProcessServerBuilder.forName(NOME).addService(falsa).build().start();
            Runtime.getRuntime().addShutdownHook(new Thread(servidor::shutdownNow));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return falsa;
    }

    @Override
    public void consultarVeiculo(PedidoVeiculo pedido, StreamObserver<EstadoVeiculo> resposta) {
        Context.current().addListener(contexto -> consultaCancelada.set(true), Runnable::run);
        dormir(demoraNaConsulta);
        Long motorista = motoristas.get(pedido.getVeiculoId());
        if (motorista == null) {
            resposta.onError(Status.NOT_FOUND.asRuntimeException());
            return;
        }
        resposta.onNext(EstadoVeiculo.newBuilder().setVeiculoId(pedido.getVeiculoId()).setMotoristaId(motorista).build());
        resposta.onCompleted();
    }

    @Override
    public void acompanharFrota(PedidoFrota pedido, StreamObserver<Posicao> saida) {
        pedidosDaFrota.add(pedido.getDesdeMs());
        fluxoDaFrota = (ServerCallStreamObserver<Posicao>) saida;
    }

    public boolean frotaAberta() {
        return fluxoDaFrota != null && !fluxoDaFrota.isCancelled();
    }

    public void empurrar(Posicao posicao) {
        fluxoDaFrota.onNext(posicao);
    }

    /** The stream drops, as when Ingestao restarts. */
    public void derrubarFrota() {
        ServerCallStreamObserver<Posicao> fluxo = fluxoDaFrota;
        fluxoDaFrota = null;
        fluxo.onError(Status.UNAVAILABLE.withDescription("ingestao reiniciando").asRuntimeException());
    }

    public void reiniciar() {
        demoraNaConsulta = Duration.ZERO;
        consultaCancelada.set(false);
        pedidosDaFrota.clear();
        fluxoDaFrota = null;
    }

    private static void dormir(Duration tempo) {
        try {
            Thread.sleep(tempo);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
