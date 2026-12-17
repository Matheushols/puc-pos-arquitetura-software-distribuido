package br.pucminas.rotaviva.central;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import br.pucminas.rotaviva.monitoramento.v1.Alerta;
import br.pucminas.rotaviva.monitoramento.v1.AlertasGrpc;
import br.pucminas.rotaviva.monitoramento.v1.FiltroAlertas;
import br.pucminas.rotaviva.monitoramento.v1.NovoAlerta;
import br.pucminas.rotaviva.monitoramento.v1.StatusAlerta;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.stub.StreamObserver;

/** Monitoramento stand-in: keeps the alerts Central registers and pushes alerts to Central's subscription. */
public final class MonitoramentoFalso extends AlertasGrpc.AlertasImplBase {

    public static final String NOME = "monitoramento-falso";

    public final List<NovoAlerta> registrados = new CopyOnWriteArrayList<>();
    private final List<StreamObserver<Alerta>> assinantes = new CopyOnWriteArrayList<>();

    static MonitoramentoFalso subir() {
        MonitoramentoFalso falso = new MonitoramentoFalso();
        try {
            InProcessServerBuilder.forName(NOME).directExecutor().addService(falso).build().start();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return falso;
    }

    void reiniciar() {
        registrados.clear();
    }

    public boolean assinado() {
        return !assinantes.isEmpty();
    }

    public void empurrar(Alerta alerta) {
        assinantes.forEach(assinante -> assinante.onNext(alerta.toBuilder().setStatus(StatusAlerta.ABERTO).build()));
    }

    @Override
    public void acompanharAlertas(FiltroAlertas filtro, StreamObserver<Alerta> saida) {
        assinantes.add(saida);
    }

    @Override
    public void registrarAlerta(NovoAlerta novo, StreamObserver<Alerta> resposta) {
        registrados.add(novo);
        resposta.onNext(Alerta.newBuilder().setId("alerta-" + registrados.size()).setVeiculoId(novo.getVeiculoId())
                .setTipo(novo.getTipo()).build());
        resposta.onCompleted();
    }
}
