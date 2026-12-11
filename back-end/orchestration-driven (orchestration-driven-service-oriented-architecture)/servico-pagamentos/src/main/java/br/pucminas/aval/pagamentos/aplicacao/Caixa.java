package br.pucminas.aval.pagamentos.aplicacao;

import br.pucminas.aval.comum.erros.RegraVioladaException;
import br.pucminas.aval.pagamentos.dominio.Reserva;
import br.pucminas.aval.pagamentos.dominio.StatusReserva;
import br.pucminas.aval.pagamentos.persistencia.RepositorioCaixa;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

/**
 * RN13 and its compensation. Both operations are idempotent and commute (section 10.4): a release that arrives before
 * the reservation leaves a LIBERADA mark, and the late reservation finds it and takes nothing from the cash.
 */
@Service
public class Caixa {

    private static final Logger LOG = LoggerFactory.getLogger(Caixa.class);

    private final RepositorioCaixa repositorio;
    private final Clock relogio;

    public Caixa(RepositorioCaixa repositorio, Clock relogio) {
        this.repositorio = repositorio;
        this.relogio = relogio;
    }

    @Transactional
    public Reserva reservar(UUID pedidoId, BigDecimal valor) {
        Optional<Reserva> existente = repositorio.reservaDoPedidoParaAlterar(pedidoId);
        if (existente.isPresent()) {
            return existente.get();
        }
        if (!repositorio.debitarCaixa(valor)) {
            throw new RegraVioladaException("Caixa insuficiente para reservar " + valor.toPlainString() + ".");
        }
        Reserva reserva = repositorio.inserirReserva(pedidoId, valor, StatusReserva.RESERVADA, relogio.instant());
        if (reserva.status() != StatusReserva.RESERVADA || reserva.valor().compareTo(valor) != 0) {
            // A concurrent call or release won the unique key: give the amount back.
            repositorio.creditarCaixa(valor);
        }
        return reserva;
    }

    @Transactional
    public void liberar(UUID pedidoId) {
        Optional<Reserva> existente = repositorio.reservaDoPedidoParaAlterar(pedidoId);
        if (existente.isEmpty()) {
            repositorio.inserirReserva(pedidoId, BigDecimal.ZERO, StatusReserva.LIBERADA, relogio.instant());
            LOG.info("Liberação do pedido {} chegou antes da reserva: registrada como já liberada", pedidoId);
            return;
        }
        Reserva reserva = existente.get();
        switch (reserva.status()) {
            case RESERVADA -> {
                repositorio.mudarStatus(reserva.id(), StatusReserva.LIBERADA, relogio.instant());
                repositorio.creditarCaixa(reserva.valor());
            }
            case LIBERADA -> LOG.debug("Reserva do pedido {} já estava liberada", pedidoId);
            // After the PIX there is no way back (section 10.3): the release has nothing to undo.
            case UTILIZADA -> LOG.warn("Liberação ignorada: a reserva do pedido {} já foi usada no PIX", pedidoId);
        }
    }

    public BigDecimal saldoDisponivel() {
        return repositorio.saldoDisponivel();
    }
}
