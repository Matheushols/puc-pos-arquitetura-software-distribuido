package br.pucminas.rotaviva.monitoramento.grpc;

import java.time.Clock;
import java.util.UUID;

import org.springframework.stereotype.Component;

import br.pucminas.rotaviva.monitoramento.PropriedadesMonitoramento;
import br.pucminas.rotaviva.monitoramento.avaliacao.DistribuidorAlertas;
import br.pucminas.rotaviva.monitoramento.persistencia.AlertaRepository;
import br.pucminas.rotaviva.monitoramento.v1.Alerta;
import br.pucminas.rotaviva.monitoramento.v1.AlertasGrpc;
import br.pucminas.rotaviva.monitoramento.v1.FiltroAlertas;
import br.pucminas.rotaviva.monitoramento.v1.NovoAlerta;
import br.pucminas.rotaviva.monitoramento.v1.Reconhecimento;
import br.pucminas.rotaviva.monitoramento.v1.Severidade;
import br.pucminas.rotaviva.monitoramento.v1.StatusAlerta;
import br.pucminas.rotaviva.monitoramento.v1.TipoAlerta;
import br.pucminas.rotaviva.plataforma.erros.ErroRpc;
import br.pucminas.rotaviva.plataforma.fluxo.FluxoDoAssinante;
import br.pucminas.rotaviva.plataforma.seguranca.Chamador;
import br.pucminas.rotaviva.plataforma.seguranca.Papel;
import io.grpc.stub.StreamObserver;

/** RF08: alerts to the center, live (server streaming), and their acknowledgment. */
@Component
public class AlertasServico extends AlertasGrpc.AlertasImplBase {

    private final AlertaRepository alertas;
    private final DistribuidorAlertas distribuidor;
    private final PropriedadesMonitoramento propriedades;
    private final Clock relogio;

    public AlertasServico(AlertaRepository alertas, DistribuidorAlertas distribuidor,
            PropriedadesMonitoramento propriedades, Clock relogio) {
        this.alertas = alertas;
        this.distribuidor = distribuidor;
        this.propriedades = propriedades;
        this.relogio = relogio;
    }

    @Override
    public void acompanharAlertas(FiltroAlertas filtro, StreamObserver<Alerta> saida) {
        Chamador.atual().exigirPapel(Papel.OPERADOR, Papel.GESTOR);
        FluxoDoAssinante<Alerta> fluxo = new FluxoDoAssinante<>(saida, propriedades.limiteAssinante());
        // Subscribes first: an alert raised while the open ones are read may come twice, never zero times.
        distribuidor.assinar(filtro.getVeiculoId(), fluxo);
        if (filtro.getIncluirAbertos()) {
            alertas.naoResolvidos(filtro.getVeiculoId()).forEach(fluxo::enviar);
        }
    }

    @Override
    public void reconhecerAlerta(Reconhecimento pedido, StreamObserver<Alerta> resposta) {
        Chamador chamador = Chamador.atual();
        chamador.exigirPapel(Papel.OPERADOR);
        UUID id = idValido(pedido.getAlertaId());
        Alerta atual = alertas.porId(id).orElseThrow(() -> ErroRpc.naoEncontrado("alerta " + id + " nao encontrado"));
        if (atual.getStatus() == StatusAlerta.RESOLVIDO) {
            throw ErroRpc.precondicaoFalhou("alerta ja resolvido");
        }
        Alerta reconhecido = alertas.reconhecer(id, chamador.nome(), relogio.instant());
        if (atual.getStatus() == StatusAlerta.ABERTO) {
            distribuidor.publicarDepoisDoCommit(reconhecido);
        }
        resposta.onNext(reconhecido);
        resposta.onCompleted();
    }

    /** Internal only: Central raises ORDEM_SEM_CONFIRMACAO after 3 sends without confirmation (RN11). */
    @Override
    public void registrarAlerta(NovoAlerta novo, StreamObserver<Alerta> resposta) {
        Chamador.atual().exigirInterno();
        if (novo.getVeiculoId() == 0) {
            throw ErroRpc.argumentoInvalido("veiculo_id", "obrigatorio");
        }
        if (novo.getTipo() == TipoAlerta.TIPO_ALERTA_NAO_INFORMADO || novo.getTipo() == TipoAlerta.UNRECOGNIZED) {
            throw ErroRpc.argumentoInvalido("tipo", "obrigatorio");
        }
        Severidade severidade = novo.getSeveridade() == Severidade.SEVERIDADE_NAO_INFORMADA
                ? Severidade.ATENCAO : novo.getSeveridade();
        Alerta alerta = alertas.inserir(new AlertaRepository.NovoRegistro(novo.getVeiculoId(), null, novo.getTipo(),
                severidade, relogio.instant(), novo.getDescricao(), 0));
        distribuidor.publicarDepoisDoCommit(alerta);
        resposta.onNext(alerta);
        resposta.onCompleted();
    }

    private static UUID idValido(String id) {
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            throw ErroRpc.argumentoInvalido("alerta_id", "identificador invalido");
        }
    }
}
