package br.pucminas.rango.business;

import br.pucminas.rango.business.excecao.TransicaoInvalidaException;
import br.pucminas.rango.model.StatusPedido;
import br.pucminas.rango.persistence.PedidoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** RN17: cancels orders the restaurant left in CRIADO for longer than the confirmation deadline. */
@Component
public class CancelamentoAutomaticoJob {

    private static final Logger LOG = LoggerFactory.getLogger(CancelamentoAutomaticoJob.class);

    private final PedidoRepository pedidos;
    private final PedidoService pedidoService;
    private final Duration prazoParaConfirmar;
    private final Clock relogio;

    public CancelamentoAutomaticoJob(PedidoRepository pedidos, PedidoService pedidoService,
                                     RangoProperties propriedades, Clock relogio) {
        this.pedidos = pedidos;
        this.pedidoService = pedidoService;
        this.prazoParaConfirmar = Duration.ofMinutes(propriedades.pedido().minutosParaConfirmacao());
        this.relogio = relogio;
    }

    @Scheduled(fixedDelayString = "${rango.agendamento.intervalo:PT1M}")
    public void executar() {
        cancelarExpirados();
    }

    /** Each order is cancelled in its own transaction, so one failure does not undo the others. */
    public int cancelarExpirados() {
        Instant limite = relogio.instant().minus(prazoParaConfirmar);
        List<Long> expirados = pedidos.buscarIdsPorStatusCriadosAntesDe(StatusPedido.CRIADO, limite);
        int cancelados = (int) expirados.stream().filter(this::tentarExpirar).count();
        if (cancelados > 0) {
            LOG.info("{} pedido(s) cancelado(s) por falta de confirmação", cancelados);
        }
        return cancelados;
    }

    private boolean tentarExpirar(Long pedidoId) {
        try {
            pedidoService.expirar(pedidoId);
            return true;
        } catch (TransicaoInvalidaException | OptimisticLockingFailureException mudouAntes) {
            LOG.info("Pedido {} mudou de status antes de expirar", pedidoId);
            return false;
        }
    }
}
