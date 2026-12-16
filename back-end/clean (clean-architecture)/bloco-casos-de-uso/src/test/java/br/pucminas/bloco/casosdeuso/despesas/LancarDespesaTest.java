package br.pucminas.bloco.casosdeuso.despesas;

import br.pucminas.bloco.casosdeuso.fechamento.PedidoFechamento;
import br.pucminas.bloco.casosdeuso.memoria.Cenario;
import br.pucminas.bloco.casosdeuso.memoria.Espiao;
import br.pucminas.bloco.casosdeuso.memoria.SaidaFechamentoEspia;
import br.pucminas.bloco.entidades.Categoria;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.Dinheiro;
import org.junit.jupiter.api.Test;

import static br.pucminas.bloco.casosdeuso.memoria.Cenario.DEZEMBRO;
import static br.pucminas.bloco.casosdeuso.memoria.Cenario.IPE;
import static br.pucminas.bloco.casosdeuso.memoria.Cenario.SINDICO;
import static org.assertj.core.api.Assertions.assertThat;

class LancarDespesaTest {

    private final Cenario cenario = new Cenario();
    private final Espiao<SaidaDespesa> espiao = Espiao.de(SaidaDespesa.class);

    @Test
    void despesaNaCompetenciaAberta() {
        cenario.lancarDespesa().executar(despesa(Competencia.de("2027-01")), espiao.saida());

        RespostaDespesa resposta = espiao.resposta(RespostaDespesa.class);
        assertThat(resposta.descricao()).isEqualTo("Jardinagem");
        assertThat(cenario.despesas.daCompetencia(IPE, Competencia.de("2027-01"))).hasSize(1);
    }

    @Test
    void t06DespesaEmCompetenciaFechadaEhRecusada() {
        cenario.fecharMesERatear().executar(new PedidoFechamento(SINDICO, IPE, DEZEMBRO), new SaidaFechamentoEspia());

        cenario.lancarDespesa().executar(despesa(DEZEMBRO), espiao.saida());

        assertThat(espiao.metodo()).isEqualTo("competenciaFechada");
        assertThat(cenario.despesas.daCompetencia(IPE, DEZEMBRO)).hasSize(7);
    }

    @Test
    void condominoNaoLancaDespesa() {
        cenario.lancarDespesa().executar(new PedidoDespesa(Cenario.morador("302"), IPE, Competencia.de("2027-01"),
                Categoria.OUTRAS, "x", Dinheiro.de("1.00")), espiao.saida());

        assertThat(espiao.metodo()).isEqualTo("acessoNegado");
    }

    private static PedidoDespesa despesa(Competencia competencia) {
        return new PedidoDespesa(SINDICO, IPE, competencia, Categoria.MANUTENCAO, "Jardinagem", Dinheiro.de("320.00"));
    }
}
