package br.pucminas.chave.financeiro.aplicacao;

import br.pucminas.chave.financeiro.dominio.ContratosFinanceiros;
import br.pucminas.chave.financeiro.dominio.Repasse;
import br.pucminas.chave.financeiro.dominio.Repasses;
import br.pucminas.chave.financeiro.dominio.eventos.PagamentoRegistrado;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDate;

/** RF09: every payment becomes a transfer to the owner, made on its date by the daily job. */
@Service
public class RepasseAoProprietario {

    private final Repasses repasses;
    private final ContratosFinanceiros contratos;
    private final TransactionTemplate transacao;
    private final RegrasFinanceiras regras;
    private final Clock relogio;

    RepasseAoProprietario(Repasses repasses, ContratosFinanceiros contratos, TransactionTemplate transacao,
                          RegrasFinanceiras regras, Clock relogio) {
        this.repasses = repasses;
        this.contratos = contratos;
        this.transacao = transacao;
        this.regras = regras;
        this.relogio = relogio;
    }

    @ApplicationModuleListener
    void pagamentoRegistrado(PagamentoRegistrado pagamento) {
        if (repasses.existeParaCobranca(pagamento.cobrancaId())) return;
        var contrato = contratos.porId(pagamento.contratoId()).orElseThrow();
        repasses.salvar(Repasse.doPagamento(pagamento, contrato, regras.diasUteisParaRepasse()));
    }

    @Scheduled(cron = "0 0 7 * * *", zone = "America/Sao_Paulo")
    public int realizarDoDia() {
        LocalDate hoje = LocalDate.now(relogio);
        int realizados = 0;
        for (var id : repasses.previstosAte(hoje)) {
            Boolean realizou = transacao.execute(status -> {
                Repasse repasse = repasses.porId(id).orElseThrow();
                boolean mudou = repasse.realizarSeChegouODia(hoje);
                if (mudou) repasses.salvar(repasse);
                return mudou;
            });
            if (Boolean.TRUE.equals(realizou)) realizados++;
        }
        return realizados;
    }
}
