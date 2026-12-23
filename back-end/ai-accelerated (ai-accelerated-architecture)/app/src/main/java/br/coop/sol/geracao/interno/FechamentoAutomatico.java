package br.coop.sol.geracao.interno;

import br.coop.sol.geracao.MedicaoDaGeracao;
import br.coop.sol.geracao.Usina;
import br.coop.sol.geracao.Usinas;
import br.coop.sol.plataforma.erros.RegraViolada;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.YearMonth;

/** Closes the previous month as soon as every day of it was read. */
@Component
@ConditionalOnProperty("sol.tarefas.ativas")
class FechamentoAutomatico {

    private static final Logger log = LoggerFactory.getLogger(FechamentoAutomatico.class);

    private final Usinas usinas;
    private final RepositorioDeGeracao repositorio;
    private final MedicaoDaGeracao medicao;
    private final Clock relogio;

    FechamentoAutomatico(Usinas usinas, RepositorioDeGeracao repositorio, MedicaoDaGeracao medicao, Clock relogio) {
        this.usinas = usinas;
        this.repositorio = repositorio;
        this.medicao = medicao;
        this.relogio = relogio;
    }

    @Scheduled(cron = "0 0 3 * * *", zone = "${sol.fuso}")
    void fecharMesAnterior() {
        YearMonth anterior = YearMonth.now(relogio).minusMonths(1);
        usinas.todas().stream()
                .filter(usina -> !repositorio.fechada(usina.id(), anterior))
                .forEach(usina -> fechar(usina, anterior));
    }

    private void fechar(Usina usina, YearMonth mes) {
        try {
            medicao.fechar(usina.id(), mes);
        } catch (RegraViolada recusa) {
            log.warn("Usina {} sem fechamento de {}: {}", usina.nome(), mes, recusa.getMessage());
        }
    }
}
