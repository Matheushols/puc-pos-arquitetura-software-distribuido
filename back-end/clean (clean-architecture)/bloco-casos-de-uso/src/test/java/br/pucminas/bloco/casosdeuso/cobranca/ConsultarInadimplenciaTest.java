package br.pucminas.bloco.casosdeuso.cobranca;

import br.pucminas.bloco.casosdeuso.memoria.Cenario;
import br.pucminas.bloco.casosdeuso.memoria.Espiao;
import br.pucminas.bloco.entidades.Dinheiro;
import br.pucminas.bloco.entidades.StatusCobranca;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static br.pucminas.bloco.casosdeuso.memoria.Cenario.DEZEMBRO;
import static br.pucminas.bloco.casosdeuso.memoria.Cenario.IPE;
import static org.assertj.core.api.Assertions.assertThat;

class ConsultarInadimplenciaTest {

    private final Cenario cenario = CobrancaDoExemplo.dezembroCobrado();

    @Test
    void ninguemEstaInadimplenteNoDiaDoVencimento() {
        cenario.relogio.irPara("2027-01-05T18:00");
        Espiao<SaidaInadimplencia> espiao = Espiao.de(SaidaInadimplencia.class);

        cenario.consultarInadimplencia().executar(new PedidoInadimplencia(Cenario.SINDICO, IPE), espiao.saida());

        assertThat(espiao.resposta(RespostaInadimplencia.class).unidades()).isEmpty();
    }

    @Test
    void t11UnidadeComCotaVencidaApareceEmInadimplentes() {
        pagarTodasMenos("504");
        cenario.relogio.irPara("2027-01-10T09:00");
        Espiao<SaidaInadimplencia> espiao = Espiao.de(SaidaInadimplencia.class);

        cenario.consultarInadimplencia().executar(new PedidoInadimplencia(Cenario.SINDICO, IPE), espiao.saida());

        RespostaInadimplencia resposta = espiao.resposta(RespostaInadimplencia.class);
        assertThat(resposta.unidades()).singleElement().satisfies(linha -> {
            assertThat(linha.unidade()).isEqualTo("504");
            assertThat(linha.valorOriginal()).isEqualTo(Dinheiro.de("730.72"));
            // 2% penalty (14.61) and 5 days of interest (730.72 x 1% x 5/30 = 1.22).
            assertThat(linha.encargos()).isEqualTo(Dinheiro.de("15.83"));
            assertThat(linha.totalDevido()).isEqualTo(Dinheiro.de("746.55"));
        });
    }

    @Test
    void condominoVeAPropriaCobrancaComoVencidaMasNaoVeALista() {
        cenario.relogio.irPara("2027-01-10T09:00");
        Espiao<SaidaInadimplencia> lista = Espiao.de(SaidaInadimplencia.class);
        Espiao<SaidaCobrancasDaUnidade> propria = Espiao.de(SaidaCobrancasDaUnidade.class);

        cenario.consultarInadimplencia().executar(new PedidoInadimplencia(Cenario.morador("504"), IPE), lista.saida());
        cenario.consultarCobrancasDaUnidade().executar(
                new PedidoCobrancasDaUnidade(Cenario.morador("504"), cenario.unidade("504").id()), propria.saida());

        assertThat(lista.metodo()).isEqualTo("acessoNegado");
        assertThat(propria.resposta(RespostaCobrancasDaUnidade.class).cobrancas()).singleElement()
                .satisfies(c -> assertThat(c.status()).isEqualTo(StatusCobranca.VENCIDA));
    }

    @Test
    void condominoNaoVeCobrancasDeOutraUnidade() {
        Espiao<SaidaCobrancasDaUnidade> espiao = Espiao.de(SaidaCobrancasDaUnidade.class);

        cenario.consultarCobrancasDaUnidade().executar(
                new PedidoCobrancasDaUnidade(Cenario.morador("302"), cenario.unidade("504").id()), espiao.saida());

        assertThat(espiao.metodo()).isEqualTo("acessoNegado");
    }

    private void pagarTodasMenos(String identificacao) {
        var unidadeDevedora = cenario.unidade(identificacao).id();
        cenario.cobrancas.daCompetencia(IPE, DEZEMBRO).stream()
                .filter(c -> !c.unidade().equals(unidadeDevedora))
                .forEach(c -> cenario.registrarPagamento().executar(
                        new PedidoPagamento(c.nossoNumero(), LocalDate.of(2027, 1, 5), c.total()),
                        Espiao.de(SaidaPagamento.class).saida()));
    }
}
