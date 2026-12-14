package br.pucminas.chave.financeiro.dominio;

import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.financeiro.dominio.eventos.PagamentoRegistrado;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class RepasseTest {

    private final ContratoFinanceiro contrato = ContratoDoExemplo.projecao();

    private Repasse repasseDe(String valor, LocalDate recebidoEm) {
        var pagamento = new PagamentoRegistrado(CobrancaId.novo(), contrato.contratoId(), Dinheiro.de(valor),
                recebidoEm);
        return Repasse.doPagamento(pagamento, contrato, 2);
    }

    @Test
    void t12RepasseDeUmMesCheio() {
        Repasse repasse = repasseDe("2800.00", LocalDate.of(2027, 3, 10));

        assertThat(repasse.taxa()).isEqualTo(Dinheiro.de("224.00"));
        assertThat(repasse.liquido()).isEqualTo(Dinheiro.de("2576.00"));
    }

    @Test
    void encargosTambemSaoRepassadosComATaxa() {
        assertThat(repasseDe("3226.40", LocalDate.of(2028, 4, 18)).liquido()).isEqualTo(Dinheiro.de("2968.29"));
    }

    @Test
    void doisDiasUteisPulamOFimDeSemana() {
        // Thursday 2028-04-20 + 2 business days = Monday 2028-04-24.
        assertThat(repasseDe("2926.00", LocalDate.of(2028, 4, 20)).previsto()).isEqualTo(LocalDate.of(2028, 4, 24));
        // Tuesday 2028-04-18 + 2 = Thursday 2028-04-20.
        assertThat(repasseDe("3226.40", LocalDate.of(2028, 4, 18)).previsto()).isEqualTo(LocalDate.of(2028, 4, 20));
    }
}
