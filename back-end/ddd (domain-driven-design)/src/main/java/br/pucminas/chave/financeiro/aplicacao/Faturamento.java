package br.pucminas.chave.financeiro.aplicacao;

import br.pucminas.chave.comum.Competencia;
import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.financeiro.dominio.Cobranca;
import br.pucminas.chave.financeiro.dominio.Cobrancas;
import br.pucminas.chave.financeiro.dominio.ContratoFinanceiro;
import br.pucminas.chave.financeiro.dominio.ContratosFinanceiros;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDate;

/**
 * RF07 and section 16.3: each rent charge is created 10 days before its due date, and charges past their due date
 * become overdue. Competências missed while the job did not run are created in order.
 */
@Service
public class Faturamento {

    public record Resultado(int geradas, int vencidas) {
    }

    private final ContratosFinanceiros contratos;
    private final Cobrancas cobrancas;
    private final ApplicationEventPublisher eventos;
    private final TransactionTemplate transacao;
    private final RegrasFinanceiras regras;
    private final Clock relogio;

    Faturamento(ContratosFinanceiros contratos, Cobrancas cobrancas, ApplicationEventPublisher eventos,
                TransactionTemplate transacao, RegrasFinanceiras regras, Clock relogio) {
        this.contratos = contratos;
        this.cobrancas = cobrancas;
        this.eventos = eventos;
        this.transacao = transacao;
        this.regras = regras;
        this.relogio = relogio;
    }

    @Scheduled(cron = "0 0 1 * * *", zone = "America/Sao_Paulo")
    public Resultado executarDoDia() {
        LocalDate hoje = LocalDate.now(relogio);
        LocalDate limiteDeVencimento = hoje.plusDays(regras.diasDeAntecedenciaDaCobranca());
        int geradas = 0;
        for (ContratoId id : contratos.naoAcertados()) {
            Integer doContrato = transacao.execute(status -> gerarAte(id, limiteDeVencimento));
            geradas += doContrato == null ? 0 : doContrato;
        }
        return new Resultado(geradas, marcarVencidas(hoje));
    }

    /** Creates, in the current transaction, every rent charge of the lease due on or before {@code limite}. */
    int gerarAte(ContratoId id, LocalDate limiteDeVencimento) {
        ContratoFinanceiro contrato = contratos.porId(id).orElseThrow();
        int geradas = 0;
        for (Competencia competencia : contrato.competencias()) {
            if (contrato.vencimentoDa(competencia).isAfter(limiteDeVencimento)) break;
            if (cobrancas.existeAluguel(id, competencia)) continue;
            Cobranca cobranca = Cobranca.doAluguel(contrato, competencia);
            cobrancas.salvar(cobranca);
            eventos.publishEvent(cobranca.geracao());
            geradas++;
        }
        return geradas;
    }

    /** Creates every rent charge left until the move-out, whatever its due date (used by the settlement). */
    void gerarTodasAteASaida(ContratoId id) {
        gerarAte(id, LocalDate.MAX);
    }

    private int marcarVencidas(LocalDate hoje) {
        int vencidas = 0;
        for (var id : cobrancas.abertasComVencimentoAntesDe(hoje)) {
            Boolean venceu = transacao.execute(status -> {
                Cobranca cobranca = cobrancas.porId(id).orElseThrow();
                boolean mudou = cobranca.marcarVencidaSePassou(hoje);
                if (mudou) cobrancas.salvar(cobranca);
                return mudou;
            });
            if (Boolean.TRUE.equals(venceu)) vencidas++;
        }
        return vencidas;
    }
}
