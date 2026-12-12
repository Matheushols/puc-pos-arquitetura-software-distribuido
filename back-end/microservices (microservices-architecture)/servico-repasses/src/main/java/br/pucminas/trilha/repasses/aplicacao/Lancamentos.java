package br.pucminas.trilha.repasses.aplicacao;

import br.pucminas.trilha.repasses.dominio.Calculo;
import br.pucminas.trilha.repasses.dominio.Competencia;
import br.pucminas.trilha.repasses.dominio.StatusLancamento;
import br.pucminas.trilha.repasses.eventos.AssinaturaCobrada;
import br.pucminas.trilha.repasses.eventos.MinutosAssistidosDoDia;
import br.pucminas.trilha.repasses.eventos.Reembolsado;
import br.pucminas.trilha.repasses.eventos.VendaAvulsaConfirmada;
import br.pucminas.trilha.repasses.persistencia.Livro;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;

/** What each event means for the ledger (section 15.3). Handlers run in the consumer's transaction. */
@Service
public class Lancamentos {

    static final String VENDA = "VENDA";
    static final String FUNDO = "FUNDO";
    private static final String ASSINATURA = "ASSINATURA";
    private static final String COMPRA = "COMPRA";
    /** RN05 window: the entry is confirmed when no refund can come anymore. */
    private static final Duration PRAZO_DE_REEMBOLSO = Duration.ofDays(8);

    private final Livro livro;
    private final Clock relogio;

    public Lancamentos(Livro livro, Clock relogio) {
        this.livro = livro;
        this.relogio = relogio;
    }

    /** RN15: 70% of the net value, provisional until the refund window closes. */
    public void vendaConfirmada(VendaAvulsaConfirmada venda) {
        String instrutor = instrutorDo(venda.cursoId());
        livro.lancar(instrutor, Competencia.de(venda.pagaEm()), VENDA, venda.compraId().toString(), venda.cursoId(),
                Calculo.repasseDaVenda(venda.valor()), StatusLancamento.PROVISORIO, relogio.instant(),
                venda.pagaEm().plus(PRAZO_DE_REEMBOLSO));
    }

    public void assinaturaCobrada(AssinaturaCobrada cobranca) {
        livro.registrarReceita(cobranca.cobrancaId(), cobranca.assinaturaId(), Competencia.de(cobranca.cobradaEm()),
                cobranca.valor());
    }

    /** The saga of section 9.4: the provisional entry is cancelled, or the subscription leaves the revenue. */
    public void reembolsado(Reembolsado reembolso) {
        if (COMPRA.equals(reembolso.origem())) {
            livro.cancelar(VENDA, reembolso.referenciaId().toString());
        } else {
            livro.estornarReceita(reembolso.referenciaId());
        }
    }

    /** RN16 counts only minutes of subscribers: buyers of a single course paid the instructor through RN15. */
    public void minutosDoDia(MinutosAssistidosDoDia minutos) {
        if (!ASSINATURA.equals(minutos.origem())) {
            return;
        }
        livro.somarMinutos(instrutorDo(minutos.cursoId()), minutos.cursoId(), minutos.dia(), minutos.segundos());
    }

    @Scheduled(cron = "${trilha.repasses.confirmacao-cron:0 15 * * * *}", zone = "America/Sao_Paulo")
    @Transactional
    public int confirmarVencidos() {
        return livro.confirmarVencidos(relogio.instant());
    }

    /** The catalog event comes first in practice; if not, the error handler retries until it does. */
    private String instrutorDo(String cursoId) {
        return livro.instrutorDo(cursoId).orElseThrow(
                () -> new IllegalStateException("Curso ainda desconhecido pelos Repasses: " + cursoId));
    }
}
