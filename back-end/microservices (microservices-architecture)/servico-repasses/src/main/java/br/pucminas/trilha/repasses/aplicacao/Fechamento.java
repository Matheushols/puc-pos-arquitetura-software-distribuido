package br.pucminas.trilha.repasses.aplicacao;

import br.pucminas.trilha.plataforma.erros.ConflitoException;
import br.pucminas.trilha.plataforma.outbox.Publicador;
import br.pucminas.trilha.repasses.dominio.Calculo;
import br.pucminas.trilha.repasses.dominio.Competencia;
import br.pucminas.trilha.repasses.dominio.StatusLancamento;
import br.pucminas.trilha.repasses.eventos.RepasseFechado;
import br.pucminas.trilha.repasses.persistencia.Livro;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * RN16 and RN17: on the 5th day the fund of the previous month is split by minutes, confirmed entries are paid and
 * each instructor gets a RepasseFechado. A month is closed once; closing again is a conflict.
 */
@Service
public class Fechamento {

    private final Livro livro;
    private final Lancamentos lancamentos;
    private final Publicador publicador;
    private final Clock relogio;

    public Fechamento(Livro livro, Lancamentos lancamentos, Publicador publicador, Clock relogio) {
        this.livro = livro;
        this.lancamentos = lancamentos;
        this.publicador = publicador;
        this.relogio = relogio;
    }

    @Scheduled(cron = "${trilha.repasses.fechamento-cron:0 0 6 5 * *}", zone = "America/Sao_Paulo")
    public void fecharMesAnterior() {
        String competencia = Competencia.anterior(LocalDate.ofInstant(relogio.instant(), Competencia.FUSO));
        if (!livro.jaFechado(competencia)) {
            fechar(competencia);
        }
    }

    @Transactional
    public Livro.Fechamento fechar(String competencia) {
        livro.travarFechamento(competencia);
        if (livro.jaFechado(competencia)) {
            throw new ConflitoException("O repasse de " + competencia + " já foi fechado.");
        }
        lancamentos.confirmarVencidos();
        BigDecimal bruto = livro.receitaBruta(competencia);
        BigDecimal fundo = Calculo.fundo(bruto);
        List<Livro.MinutosDoInstrutor> minutos = livro.minutosPorInstrutor(competencia);
        long totais = minutos.stream().mapToLong(Livro.MinutosDoInstrutor::minutos).sum();
        for (Livro.MinutosDoInstrutor doInstrutor : minutos) {
            livro.lancar(doInstrutor.instrutorId(), competencia, Lancamentos.FUNDO,
                    competencia + ":" + doInstrutor.instrutorId(), null,
                    Calculo.parteNoFundo(fundo, doInstrutor.minutos(), totais), StatusLancamento.CONFIRMADO,
                    relogio.instant(), null);
        }
        livro.adiarProvisorios(competencia);
        livro.pagarConfirmados(competencia);
        livro.registrarFechamento(competencia, Calculo.centavos(Calculo.liquido(bruto)), fundo, totais,
                relogio.instant());
        livro.totaisPagos(competencia).forEach(total ->
                publicador.publicar(new RepasseFechado(total.instrutorId(), competencia, total.total())));
        return livro.fechamento(competencia).orElseThrow();
    }
}
