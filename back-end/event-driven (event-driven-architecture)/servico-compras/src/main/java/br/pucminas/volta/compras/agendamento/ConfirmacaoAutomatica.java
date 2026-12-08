package br.pucminas.volta.compras.agendamento;

import br.pucminas.volta.compras.aplicacao.ComprasDaLoja;
import br.pucminas.volta.compras.config.ComprasProperties;
import br.pucminas.volta.compras.dominio.Compra;
import br.pucminas.volta.compras.dominio.StatusCompra;
import br.pucminas.volta.compras.persistencia.CompraRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/** RN03: every night, purchases the store left undecided for 90 days are confirmed by the platform. */
@Component
public class ConfirmacaoAutomatica {

    private static final Logger LOG = LoggerFactory.getLogger(ConfirmacaoAutomatica.class);
    private static final int LOTE = 100;

    private final CompraRepository compras;
    private final ComprasDaLoja comprasDaLoja;
    private final Clock relogio;
    private final ComprasProperties propriedades;

    public ConfirmacaoAutomatica(CompraRepository compras, ComprasDaLoja comprasDaLoja, Clock relogio,
                                 ComprasProperties propriedades) {
        this.compras = compras;
        this.comprasDaLoja = comprasDaLoja;
        this.relogio = relogio;
        this.propriedades = propriedades;
    }

    @Scheduled(cron = "0 0 3 * * *", zone = "America/Sao_Paulo")
    public int confirmarVencidas() {
        Instant limite = relogio.instant().minus(propriedades.prazoConfirmacao());
        int confirmadas = 0;
        List<Compra> vencidas;
        do {
            vencidas = compras.findByStatusAndCompradaEmBeforeOrderByCompradaEm(StatusCompra.REGISTRADA, limite,
                    Limit.of(LOTE));
            for (Compra compra : vencidas) {
                confirmadas += confirmar(compra);
            }
        } while (vencidas.size() == LOTE);
        return confirmadas;
    }

    /** The store may decide at the same moment; then its decision wins and this one is skipped. */
    private int confirmar(Compra compra) {
        try {
            comprasDaLoja.confirmarAutomaticamente(compra.id());
            return 1;
        } catch (OptimisticLockingFailureException decididaAoMesmoTempo) {
            LOG.info("Compra {} decidida pela loja durante a confirmação automática.", compra.id());
            return 0;
        }
    }
}
