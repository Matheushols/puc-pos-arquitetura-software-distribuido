package br.coop.sol.rateio;

import br.coop.sol.geracao.Usina;
import br.coop.sol.geracao.Usinas;
import br.coop.sol.plataforma.erros.RegraViolada;
import br.coop.sol.rateio.interno.RepositorioDeCotas;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class Cotas {

    private static final BigDecimal TOTAL_DA_USINA = BigDecimal.valueOf(100);

    private final Usinas usinas;
    private final RepositorioDeCotas repositorio;
    private final ApplicationEventPublisher eventos;
    private final Clock relogio;

    Cotas(Usinas usinas, RepositorioDeCotas repositorio, ApplicationEventPublisher eventos, Clock relogio) {
        this.usinas = usinas;
        this.repositorio = repositorio;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    /** Defines the quotas from the next open cycle on. Empty when they do not all fit in the plant. */
    @Transactional
    public Optional<YearMonth> definir(UUID usinaId, List<PedidoDeCota> pedidos) {
        return definir(usinaId, pedidos, proximoCiclo(usinaId));
    }

    /** The same, from a given cycle on: the room left by someone who leaves only exists after they are gone. */
    @Transactional
    public Optional<YearMonth> definir(UUID usinaId, List<PedidoDeCota> pedidos, YearMonth ciclo) {
        Usina usina = usinas.porId(usinaId);
        List<Cota> cotas = pedidos.stream().map(pedido -> dimensionar(pedido, usina, ciclo)).toList();
        repositorio.travar(usinaId);
        exigirCicloAberto(usinaId, ciclo);
        BigDecimal pedida = cotas.stream().map(Cota::percentual).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (repositorio.maiorSomaDesde(usinaId, ciclo).add(pedida).compareTo(TOTAL_DA_USINA) > 0) {
            return Optional.empty();
        }
        repositorio.gravar(usinaId, cotas);
        cotas.forEach(cota -> eventos.publishEvent(
                new CotaDefinida(usinaId, cota.numeroUc(), cota.percentual(), ciclo)));
        return Optional.of(ciclo);
    }

    /** Removes the units from the first open cycle that is not before the given one, and returns it. */
    @Transactional
    public YearMonth encerrar(UUID usinaId, List<String> unidades, YearMonth ciclo) {
        repositorio.travar(usinaId);
        YearMonth aberto = proximoCiclo(usinaId);
        YearMonth primeiroSemCota = ciclo.isBefore(aberto) ? aberto : ciclo;
        repositorio.gravar(usinaId, unidades.stream()
                .map(numeroUc -> new Cota(numeroUc, BigDecimal.ZERO, primeiroSemCota.atDay(1)))
                .toList());
        return primeiroSemCota;
    }

    /** RN04: never the current cycle, and never one whose list the distributor already has. */
    public YearMonth proximoCiclo(UUID usinaId) {
        YearMonth seguinte = YearMonth.now(relogio).plusMonths(1);
        return repositorio.ultimoCicloEnviado(usinaId)
                .map(enviado -> enviado.plusMonths(1))
                .filter(depoisDoEnviado -> depoisDoEnviado.isAfter(seguinte))
                .orElse(seguinte);
    }

    private void exigirCicloAberto(UUID usinaId, YearMonth ciclo) {
        if (ciclo.isBefore(proximoCiclo(usinaId))) {
            throw RegraViolada.conflito("ciclo-fechado", "O rateio do ciclo " + ciclo + " não pode mais mudar.");
        }
    }

    private static Cota dimensionar(PedidoDeCota pedido, Usina usina, YearMonth ciclo) {
        if (!pedido.distribuidora().equals(usina.distribuidora())) {
            throw RegraViolada.invalida("distribuidora-diferente", "A unidade " + pedido.numeroUc() + " é da "
                    + pedido.distribuidora() + " e a usina " + usina.nome() + ", da " + usina.distribuidora() + ".");
        }
        BigDecimal percentual = DimensionamentoDeCota.percentual(pedido, usina.geracaoMensalEsperadaKwh());
        return new Cota(pedido.numeroUc(), percentual, ciclo.atDay(1));
    }
}
