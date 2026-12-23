package br.coop.sol.geracao;

import br.coop.sol.geracao.interno.RepositorioDeGeracao;
import br.coop.sol.plataforma.erros.RegraViolada;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

/** UC04: one reading per plant and day, and the monthly closing. */
@Service
public class MedicaoDaGeracao {

    private final Usinas usinas;
    private final RepositorioDeGeracao repositorio;
    private final ApplicationEventPublisher eventos;
    private final Clock relogio;

    MedicaoDaGeracao(Usinas usinas, RepositorioDeGeracao repositorio, ApplicationEventPublisher eventos,
                     Clock relogio) {
        this.usinas = usinas;
        this.repositorio = repositorio;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    /** The inverter may repeat or correct a day until the month is closed. */
    @Transactional
    public void registrar(UUID usinaId, LocalDate dia, BigDecimal injetadaKwh) {
        Usina usina = usinas.porId(usinaId);
        if (dia.isAfter(LocalDate.now(relogio))) {
            throw RegraViolada.invalida("dia-futuro", "A leitura é de um dia que ainda não terminou: " + dia + ".");
        }
        if (injetadaKwh.compareTo(usina.limiteDiarioKwh()) > 0) {
            throw RegraViolada.invalida("geracao-impossivel", "A usina " + usina.nome() + " não injeta mais que "
                    + usina.limiteDiarioKwh().toPlainString() + " kWh num dia.");
        }
        repositorio.travar(usinaId);
        if (repositorio.fechada(usinaId, YearMonth.from(dia))) {
            throw mesFechado(YearMonth.from(dia));
        }
        repositorio.gravar(usinaId, dia, injetadaKwh);
        eventos.publishEvent(new GeracaoRegistrada(usinaId, dia, injetadaKwh));
    }

    @Transactional
    public FechamentoMensalDaUsina fechar(UUID usinaId, YearMonth mes) {
        usinas.porId(usinaId);
        repositorio.travar(usinaId);
        if (repositorio.fechada(usinaId, mes)) {
            throw mesFechado(mes);
        }
        int faltam = mes.lengthOfMonth() - repositorio.diasLidos(usinaId, mes);
        if (faltam > 0) {
            throw RegraViolada.conflito("leituras-faltando", "Faltam as leituras de " + faltam + " dias de " + mes + ".");
        }
        FechamentoMensalDaUsina fechamento =
                new FechamentoMensalDaUsina(usinaId, mes, repositorio.fechar(usinaId, mes));
        eventos.publishEvent(fechamento);
        return fechamento;
    }

    private static RegraViolada mesFechado(YearMonth mes) {
        return RegraViolada.conflito("mes-fechado", "O mês " + mes + " já foi fechado para esta usina.");
    }
}
