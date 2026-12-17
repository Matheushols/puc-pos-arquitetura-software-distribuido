package br.pucminas.rotaviva.central.canal;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import br.pucminas.rotaviva.central.persistencia.OrdemRepository;
import br.pucminas.rotaviva.central.persistencia.PausaRepository;
import br.pucminas.rotaviva.central.v1.EventoConversa;
import br.pucminas.rotaviva.central.v1.MensagemMotorista;
import br.pucminas.rotaviva.plataforma.erros.ErroRpc;

/**
 * One driver's side of the Canal call: reads what the app sends, in any order, while the center writes
 * through the {@link Sessao} whenever it needs to. The first message must identify the vehicle.
 */
public final class CanalDoMotorista {

    private static final Logger log = LoggerFactory.getLogger(CanalDoMotorista.class);

    /** What the channel needs from the rest of the service. */
    public record Dependencias(SessoesMotoristas sessoes, EntregaDeOrdens entrega, OrdemRepository ordens,
            PausaRepository pausas, DistribuidorConversas conversas, Clock relogio) {
    }

    private final Sessao sessao;
    private final Dependencias dependencias;

    public CanalDoMotorista(Sessao sessao, Dependencias dependencias) {
        this.sessao = sessao;
        this.dependencias = dependencias;
    }

    public void receber(MensagemMotorista mensagem) {
        if (!sessao.identificada()) {
            identificar(mensagem);
            return;
        }
        switch (mensagem.getConteudoCase()) {
            case IDENTIFICACAO -> throw ErroRpc.argumentoInvalido("identificacao", "o canal ja foi identificado");
            case CONFIRMACAO -> confirmar(mensagem.getConfirmacao().getOrdemId());
            case INICIO_PAUSA -> dependencias.pausas().iniciar(sessao.motoristaId(), sessao.veiculoId(),
                    instante(mensagem.getInicioPausa().getInstanteMs()));
            case FIM_PAUSA -> dependencias.pausas().encerrar(sessao.motoristaId(),
                    instante(mensagem.getFimPausa().getInstanteMs()));
            case TEXTO -> {
                if (mensagem.getTexto().getTexto().isBlank()) {
                    throw ErroRpc.argumentoInvalido("texto.texto", "mensagem vazia");
                }
            }
            case CONTEUDO_NOT_SET -> throw ErroRpc.argumentoInvalido("conteudo", "mensagem sem conteudo");
        }
        publicar(mensagem);
    }

    private void identificar(MensagemMotorista mensagem) {
        if (!mensagem.hasIdentificacao() || mensagem.getIdentificacao().getVeiculoId() == 0) {
            throw ErroRpc.argumentoInvalido("identificacao.veiculo_id",
                    "a primeira mensagem do canal identifica o veiculo");
        }
        dependencias.sessoes().registrar(sessao, mensagem.getIdentificacao().getVeiculoId());
        log.info("canal aberto: motorista {} no veiculo {}", sessao.motoristaId(), sessao.veiculoId());
        dependencias.entrega().entregarPendentes(sessao);
    }

    /** RN11. A repeated or late confirmation is harmless: the order is already closed. */
    private void confirmar(String ordemId) {
        UUID id;
        try {
            id = UUID.fromString(ordemId);
        } catch (IllegalArgumentException e) {
            throw ErroRpc.argumentoInvalido("confirmacao.ordem_id", "id de ordem invalido");
        }
        if (dependencias.ordens().confirmar(id, sessao.motoristaId(), dependencias.relogio().instant()).isEmpty()) {
            log.info("confirmacao ignorada da ordem {}: nao esta em aberto para o motorista {}", id,
                    sessao.motoristaId());
        }
    }

    private void publicar(MensagemMotorista mensagem) {
        dependencias.conversas().publicar(EventoConversa.newBuilder()
                .setMotoristaId(sessao.motoristaId())
                .setVeiculoId(sessao.veiculoId())
                .setInstanteMs(dependencias.relogio().millis())
                .setMensagem(mensagem)
                .build());
    }

    /** The app's clock may be missing; then the moment the center received it is used. */
    private Instant instante(long instanteMs) {
        return instanteMs == 0 ? dependencias.relogio().instant() : Instant.ofEpochMilli(instanteMs);
    }
}
