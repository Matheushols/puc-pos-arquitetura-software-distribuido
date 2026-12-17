package br.pucminas.rotaviva.central.grpc;

import java.time.Clock;

import org.springframework.stereotype.Component;

import br.pucminas.rotaviva.central.PropriedadesCentral;
import br.pucminas.rotaviva.central.canal.CanalDoMotorista;
import br.pucminas.rotaviva.central.canal.DistribuidorConversas;
import br.pucminas.rotaviva.central.canal.EntregaDeOrdens;
import br.pucminas.rotaviva.central.canal.Sessao;
import br.pucminas.rotaviva.central.canal.SessoesMotoristas;
import br.pucminas.rotaviva.central.persistencia.OrdemRepository;
import br.pucminas.rotaviva.central.persistencia.PausaRepository;
import br.pucminas.rotaviva.central.v1.CentralGrpc;
import br.pucminas.rotaviva.central.v1.EventoConversa;
import br.pucminas.rotaviva.central.v1.FiltroConversas;
import br.pucminas.rotaviva.central.v1.MensagemCentral;
import br.pucminas.rotaviva.central.v1.MensagemMotorista;
import br.pucminas.rotaviva.central.v1.NovaOrdem;
import br.pucminas.rotaviva.central.v1.NovoTexto;
import br.pucminas.rotaviva.central.v1.Ordem;
import br.pucminas.rotaviva.central.v1.TextoLivre;
import br.pucminas.rotaviva.central.v1.TipoOrdem;
import br.pucminas.rotaviva.plataforma.erros.ErroRpc;
import br.pucminas.rotaviva.plataforma.fluxo.FluxoDoAssinante;
import br.pucminas.rotaviva.plataforma.seguranca.Chamador;
import br.pucminas.rotaviva.plataforma.seguranca.Papel;
import io.grpc.stub.StreamObserver;

/** Central (section 8.5): the bidirectional channel with the drivers' apps and the operators' side of it. */
@Component
public class CentralServico extends CentralGrpc.CentralImplBase {

    private static final int INSTRUCAO_MAXIMA = 500;
    private static final int TEXTO_MAXIMO = 1_000;

    private final SessoesMotoristas sessoes;
    private final EntregaDeOrdens entrega;
    private final OrdemRepository ordens;
    private final DistribuidorConversas conversas;
    private final CanalDoMotorista.Dependencias dependenciasDoCanal;
    private final PropriedadesCentral propriedades;
    private final Clock relogio;

    public CentralServico(SessoesMotoristas sessoes, EntregaDeOrdens entrega, OrdemRepository ordens,
            PausaRepository pausas, DistribuidorConversas conversas, PropriedadesCentral propriedades, Clock relogio) {
        this.sessoes = sessoes;
        this.entrega = entrega;
        this.ordens = ordens;
        this.conversas = conversas;
        this.propriedades = propriedades;
        this.relogio = relogio;
        this.dependenciasDoCanal = new CanalDoMotorista.Dependencias(sessoes, entrega, ordens, pausas, conversas,
                relogio);
    }

    /** RF09 and RF10: the driver is the one in the token, never a field of the message. */
    @Override
    public StreamObserver<MensagemMotorista> canal(StreamObserver<MensagemCentral> saida) {
        Chamador chamador = Chamador.atual();
        chamador.exigirPapel(Papel.MOTORISTA);
        long motoristaId = chamador.motoristaId();
        FluxoDoAssinante<MensagemCentral> fluxo = new FluxoDoAssinante<>(saida, propriedades.limiteAssinante());
        CanalDoMotorista canal = new CanalDoMotorista(new Sessao(motoristaId, fluxo), dependenciasDoCanal);
        return new StreamObserver<>() {
            @Override
            public void onNext(MensagemMotorista mensagem) {
                try {
                    canal.receber(mensagem);
                } catch (RuntimeException e) {
                    fluxo.falhar(e);
                }
            }

            @Override
            public void onError(Throwable erro) {
                // The app went away (no signal, app closed): the session leaves with the stream.
                fluxo.falhar(erro);
            }

            @Override
            public void onCompleted() {
                fluxo.concluir();
            }
        };
    }

    /** RN11 and RN12: the order is saved first and goes out now or when the channel opens again. */
    @Override
    public void enviarOrdem(NovaOrdem nova, StreamObserver<Ordem> resposta) {
        Chamador chamador = Chamador.atual();
        chamador.exigirPapel(Papel.OPERADOR);
        validar(nova);
        Ordem criada = ordens.criar(nova, chamador.nome(), relogio.instant());
        resposta.onNext(entrega.tentarEntregar(criada));
        resposta.onCompleted();
    }

    /** Free text is a chat line, not an order: it is not kept for later, so the channel must be open. */
    @Override
    public void enviarTexto(NovoTexto novo, StreamObserver<TextoLivre> resposta) {
        Chamador.atual().exigirPapel(Papel.OPERADOR);
        if (novo.getMotoristaId() == 0) {
            throw ErroRpc.argumentoInvalido("motorista_id", "informe o motorista");
        }
        if (novo.getTexto().isBlank() || novo.getTexto().length() > TEXTO_MAXIMO) {
            throw ErroRpc.argumentoInvalido("texto", "texto vazio ou com mais de " + TEXTO_MAXIMO + " caracteres");
        }
        Sessao sessao = sessoes.doMotorista(novo.getMotoristaId())
                .orElseThrow(() -> ErroRpc.precondicaoFalhou("motorista " + novo.getMotoristaId()
                        + " sem canal aberto: use uma ordem, que fica guardada ate a reconexao"));
        TextoLivre texto = TextoLivre.newBuilder().setTexto(novo.getTexto()).setInstanteMs(relogio.millis()).build();
        sessao.enviar(MensagemCentral.newBuilder().setTexto(texto).build());
        resposta.onNext(texto);
        resposta.onCompleted();
    }

    @Override
    public void acompanharConversas(FiltroConversas filtro, StreamObserver<EventoConversa> saida) {
        Chamador.atual().exigirPapel(Papel.OPERADOR, Papel.GESTOR);
        conversas.assinar(filtro.getMotoristaId(), new FluxoDoAssinante<>(saida, propriedades.limiteAssinante()));
    }

    private static void validar(NovaOrdem nova) {
        if (nova.getMotoristaId() == 0) {
            throw ErroRpc.argumentoInvalido("motorista_id", "informe o motorista");
        }
        if (nova.getTipo() == TipoOrdem.TIPO_ORDEM_NAO_INFORMADO || nova.getTipo() == TipoOrdem.UNRECOGNIZED) {
            throw ErroRpc.argumentoInvalido("tipo", "informe o tipo da ordem");
        }
        if (nova.getInstrucao().isBlank() || nova.getInstrucao().length() > INSTRUCAO_MAXIMA) {
            throw ErroRpc.argumentoInvalido("instrucao",
                    "instrucao vazia ou com mais de " + INSTRUCAO_MAXIMA + " caracteres");
        }
    }
}
