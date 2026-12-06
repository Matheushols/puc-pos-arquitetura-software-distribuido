package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.pipeline.mensagens.LancamentoCategorizado;
import br.pucminas.lastro.pipeline.mensagens.LancamentoNormalizado;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static br.pucminas.lastro.dominio.Sentido.AMBOS;
import static br.pucminas.lastro.dominio.Sentido.CREDITO;
import static br.pucminas.lastro.dominio.Sentido.DEBITO;
import static br.pucminas.lastro.pipeline.filtros.Lancamentos.normalizado;
import static org.assertj.core.api.Assertions.assertThat;

class CategorizadorTest {

    private static final LocalDate DIA = LocalDate.of(2026, 11, 9);

    /** The rules of section 14.1, given out of order on purpose. */
    private final Categorizador categorizador = new Categorizador(List.of(
            new RegraDeCategoria("PIX RECEBIDO", CREDITO, "Receita de vendas", 4, false),
            new RegraDeCategoria("TARIFA", DEBITO, "Despesas bancárias", 1, true),
            new RegraDeCategoria("SERRA AZUL", DEBITO, "Matéria-prima", 3, false),
            new RegraDeCategoria("ENERGIA", DEBITO, "Energia elétrica", 2, false)), "A classificar");

    @Test
    void quandoDuasRegrasCasamValeADeMenorPrioridade() { // T11
        LancamentoCategorizado categorizado = categorizar(normalizado(1, DIA, "-45.90", "TARIFA ENERGIA SERRA AZUL"));

        assertThat(categorizado.categoria()).isEqualTo("Despesas bancárias");
        assertThat(categorizado.prioridadeRegra()).isEqualTo(1);
        assertThat(categorizado.registrarSemTitulo()).isTrue();
    }

    @Test
    void semRegraQueCaseFicaACategoriaPadrao() { // T12
        LancamentoCategorizado categorizado = categorizar(normalizado(1, DIA, "100.00", "DEPOSITO EM DINHEIRO"));

        assertThat(categorizado.categoria()).isEqualTo("A classificar");
        assertThat(categorizado.prioridadeRegra()).isNull();
        assertThat(categorizado.registrarSemTitulo()).isFalse();
    }

    @Test
    void oSentidoDaRegraTemQueCombinarComODoLancamento() {
        assertThat(categorizar(normalizado(1, DIA, "45.90", "ESTORNO TARIFA")).categoria()).isEqualTo("A classificar");
    }

    @Test
    void regraParaAmbosOsSentidosCasaCreditoEDebito() {
        Categorizador ambos = new Categorizador(List.of(new RegraDeCategoria("TRANSF", AMBOS, "Transferências", 1, false)),
                "A classificar");
        SaidaEmMemoria<LancamentoCategorizado> saida = new SaidaEmMemoria<>();

        ambos.processar(normalizado(1, DIA, "10.00", "TRANSF ENTRE CONTAS"), saida);
        ambos.processar(normalizado(2, DIA, "-10.00", "TRANSF ENTRE CONTAS"), saida);

        assertThat(saida.emitidos).extracting(LancamentoCategorizado::categoria).containsOnly("Transferências");
    }

    private LancamentoCategorizado categorizar(LancamentoNormalizado lancamento) {
        SaidaEmMemoria<LancamentoCategorizado> saida = new SaidaEmMemoria<>();
        categorizador.processar(lancamento, saida);
        return saida.emitidos.getFirst();
    }
}
