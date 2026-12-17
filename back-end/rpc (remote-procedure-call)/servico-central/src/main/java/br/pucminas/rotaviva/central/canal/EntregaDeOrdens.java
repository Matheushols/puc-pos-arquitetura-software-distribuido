package br.pucminas.rotaviva.central.canal;

import java.time.Clock;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import br.pucminas.rotaviva.central.PropriedadesCentral;
import br.pucminas.rotaviva.central.persistencia.OrdemRepository;
import br.pucminas.rotaviva.central.persistencia.OrdemRepository.OrdemGuardada;
import br.pucminas.rotaviva.central.regras.PoliticaDeReenvio;
import br.pucminas.rotaviva.central.v1.MensagemCentral;
import br.pucminas.rotaviva.central.v1.Ordem;
import br.pucminas.rotaviva.central.v1.StatusOrdem;

/** Delivery of orders through the drivers' channels: on creation, on reconnection and on resend (RN11, RN12). */
@Component
public class EntregaDeOrdens {

    private static final Logger log = LoggerFactory.getLogger(EntregaDeOrdens.class);

    private final OrdemRepository ordens;
    private final SessoesMotoristas sessoes;
    private final EscaladaDeOrdens escalada;
    private final PoliticaDeReenvio politica;
    private final Clock relogio;

    public EntregaDeOrdens(OrdemRepository ordens, SessoesMotoristas sessoes, EscaladaDeOrdens escalada,
            PropriedadesCentral propriedades, Clock relogio) {
        this.ordens = ordens;
        this.sessoes = sessoes;
        this.escalada = escalada;
        this.politica = new PoliticaDeReenvio(propriedades.reenvioApos(), propriedades.enviosMaximos());
        this.relogio = relogio;
    }

    /** Sends the order now if the driver's channel is open; otherwise it waits as PENDENTE. */
    public Ordem tentarEntregar(Ordem ordem) {
        return sessoes.doMotorista(ordem.getMotoristaId())
                .map(sessao -> entregar(ordem, sessao))
                .orElse(ordem);
    }

    /** RN12: on (re)connection, the PENDENTE orders go out in the order they were created. */
    public void entregarPendentes(Sessao sessao) {
        ordens.pendentes(sessao.motoristaId()).forEach(ordem -> entregar(ordem, sessao));
    }

    /** RN11: orders delivered without confirmation for 5 minutes are sent again, or escalated after the 3rd send. */
    @Transactional
    public void verificarSemConfirmacao() {
        for (OrdemGuardada guardada : ordens.entreguesSemConfirmacao()) {
            Ordem ordem = guardada.ordem();
            var sessao = sessoes.doMotorista(ordem.getMotoristaId());
            var decisao = politica.decidir(ordem.getTentativa(), java.time.Instant.ofEpochMilli(ordem.getEnviadaMs()),
                    relogio.instant(), sessao.isPresent());
            switch (decisao) {
                case REENVIAR -> entregar(ordem, sessao.get());
                case VOLTAR_A_PENDENTE -> ordens.mudarStatus(UUID.fromString(ordem.getId()), StatusOrdem.PENDENTE);
                case ESCALAR -> {
                    ordens.mudarStatus(UUID.fromString(ordem.getId()), StatusOrdem.ESCALADA);
                    log.warn("ordem {} escalada: {} envios sem confirmacao", ordem.getId(), ordem.getTentativa());
                    escalada.escalar(ordem, guardada.veiculoId() == null ? 0 : guardada.veiculoId());
                }
                case AGUARDAR -> {
                }
            }
        }
    }

    private Ordem entregar(Ordem ordem, Sessao sessao) {
        Ordem enviada = ordens.registrarEnvio(UUID.fromString(ordem.getId()), sessao.veiculoId(), relogio.instant());
        sessao.enviar(MensagemCentral.newBuilder().setOrdem(enviada).build());
        return enviada;
    }
}
