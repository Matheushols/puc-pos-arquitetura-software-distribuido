package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.dominio.TipoTitulo;
import br.pucminas.lastro.pipeline.mensagens.Candidato;
import br.pucminas.lastro.pipeline.mensagens.LancamentoConciliado;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static br.pucminas.lastro.dominio.OrigemConciliacao.AUTOMATICA;
import static br.pucminas.lastro.dominio.OrigemConciliacao.REGRA;
import static br.pucminas.lastro.dominio.StatusLancamento.CONCILIADO;
import static br.pucminas.lastro.dominio.StatusLancamento.PENDENTE;
import static br.pucminas.lastro.dominio.StatusLancamento.REGISTRADO_SEM_TITULO;
import static br.pucminas.lastro.dominio.StatusLancamento.SUGESTAO;
import static br.pucminas.lastro.pipeline.filtros.Lancamentos.categorizado;
import static br.pucminas.lastro.pipeline.filtros.Lancamentos.normalizado;
import static org.assertj.core.api.Assertions.assertThat;

class ConciliadorTest {

    private static final LocalDate VENCIMENTO = LocalDate.of(2026, 11, 10);

    @Test
    void foraDaJanelaDeCincoDiasNaoECandidato() { // T13
        Conciliador conciliador = conciliador(receber(1, "890.00", VENCIMENTO, "CAFE DO PONTO"));

        LancamentoConciliado resultado = conciliar(conciliador, 1, VENCIMENTO.plusDays(6), "890.00", "PIX CAFE DO PONTO");

        assertThat(resultado.status()).isEqualTo(PENDENTE);
        assertThat(resultado.candidatos()).isEmpty();
    }

    @Test
    void valorNomeEUmDiaDeDiferencaSomam96EConciliam() { // T14
        Conciliador conciliador = conciliador(receber(1, "1250.00", VENCIMENTO, "CAFE DO PONTO"));

        LancamentoConciliado resultado = conciliar(conciliador, 1, VENCIMENTO.minusDays(1), "1250.00",
                "PIX RECEBIDO CAFE DO PONTO");

        assertThat(resultado.status()).isEqualTo(CONCILIADO);
        assertThat(resultado.origem()).isEqualTo(AUTOMATICA);
        assertThat(resultado.escolhido()).isEqualTo(new Candidato(1, 0, 96));
        assertThat(resultado.categoria()).isEqualTo("Receita de vendas"); // RN14: the bill's category wins
    }

    @Test
    void doisCandidatosCom100ViramSugestao() { // T15
        Conciliador conciliador = conciliador(
                receber(1, "890.00", VENCIMENTO, "BOM GRAO"),
                receber(2, "890.00", VENCIMENTO, "PADARIA BOM GRAO"));

        LancamentoConciliado resultado = conciliar(conciliador, 1, VENCIMENTO, "890.00", "PIX PADARIA BOM GRAO");

        assertThat(resultado.status()).isEqualTo(SUGESTAO);
        assertThat(resultado.escolhido()).isNull();
        assertThat(resultado.candidatos()).extracting(Candidato::pontuacao).containsExactly(100, 100);
        assertThat(resultado.categoria()).isEqualTo("Regra");
    }

    @Test
    void semONomeNoHistoricoOMaximoE70ENaoConciliaSozinho() { // T16, RN18
        Conciliador conciliador = conciliador(receber(1, "890.00", VENCIMENTO, "EMPORIO SABOR"));

        LancamentoConciliado resultado = conciliar(conciliador, 1, VENCIMENTO, "890.00", "PIX RECEBIDO");

        assertThat(resultado.status()).isEqualTo(SUGESTAO);
        assertThat(resultado.candidatos()).containsExactly(new Candidato(1, 0, 70));
    }

    @Test
    void umTituloConciliadoFicaReservadoParaORestoDaImportacao() { // T17, RN19
        Conciliador conciliador = conciliador(receber(1, "890.00", VENCIMENTO, "BOM GRAO"));

        LancamentoConciliado primeiro = conciliar(conciliador, 1, VENCIMENTO, "890.00", "PIX BOM GRAO");
        LancamentoConciliado segundo = conciliar(conciliador, 2, VENCIMENTO, "890.00", "PIX BOM GRAO");

        assertThat(primeiro.status()).isEqualTo(CONCILIADO);
        assertThat(segundo.status()).isEqualTo(PENDENTE);
        assertThat(segundo.candidatos()).isEmpty();
    }

    @Test
    void creditoSoCasaComTituloAReceberEDebitoComTituloAPagar() {
        Conciliador conciliador = conciliador(
                pagar(1, "612.35", VENCIMENTO, "ENERGIA ELETRICA"),
                receber(2, "612.35", VENCIMENTO, "ENERGIA ELETRICA"));

        assertThat(conciliar(conciliador, 1, VENCIMENTO, "-612.35", "DEBITO ENERGIA ELETRICA").escolhido().tituloId())
                .isEqualTo(1);
        assertThat(conciliar(conciliador, 2, VENCIMENTO, "612.35", "ESTORNO ENERGIA ELETRICA").escolhido().tituloId())
                .isEqualTo(2);
    }

    @Test
    void valorDiferenteNaoECandidato() {
        Conciliador conciliador = conciliador(receber(4, "2300.00", VENCIMENTO, "HOTEL MIRANTE"));

        assertThat(conciliar(conciliador, 1, VENCIMENTO, "2100.00", "TED RECEBIDA HOTEL MIRANTE").status())
                .isEqualTo(PENDENTE);
    }

    @Test
    void semCandidatosERegraQueRegistraFicaRegistradoSemTitulo() {
        SaidaEmMemoria<LancamentoConciliado> saida = new SaidaEmMemoria<>();

        conciliador().processar(categorizado(normalizado(1, VENCIMENTO, "-45.90", "TARIFA"), "Despesas bancárias", true), saida);

        LancamentoConciliado resultado = saida.emitidos.getFirst();
        assertThat(resultado.status()).isEqualTo(REGISTRADO_SEM_TITULO);
        assertThat(resultado.origem()).isEqualTo(REGRA);
        assertThat(resultado.categoria()).isEqualTo("Despesas bancárias");
    }

    @Test
    void sugereNoMaximoTresCandidatosEmOrdemDePontuacao() {
        Conciliador conciliador = conciliador(
                receber(1, "10.00", VENCIMENTO.plusDays(4), "FULANO"),
                receber(2, "10.00", VENCIMENTO, "FULANO"),
                receber(3, "10.00", VENCIMENTO.plusDays(2), "FULANO"),
                receber(4, "10.00", VENCIMENTO.plusDays(1), "FULANO"));

        LancamentoConciliado resultado = conciliar(conciliador, 1, VENCIMENTO, "10.00", "PIX");

        assertThat(resultado.candidatos()).extracting(Candidato::tituloId).containsExactly(2L, 4L, 3L);
        assertThat(resultado.candidatos()).extracting(Candidato::pontuacao).containsExactly(70, 66, 62);
    }

    private static LancamentoConciliado conciliar(Conciliador conciliador, int linha, LocalDate data, String valor,
                                                  String historico) {
        SaidaEmMemoria<LancamentoConciliado> saida = new SaidaEmMemoria<>();
        conciliador.processar(categorizado(normalizado(linha, data, valor, historico), "Regra", false), saida);
        return saida.emitidos.getFirst();
    }

    private static Conciliador conciliador(TituloEmAberto... titulos) {
        return new Conciliador(List.of(titulos), ParametrosConciliacao.PADRAO);
    }

    private static TituloEmAberto receber(long id, String valor, LocalDate vencimento, String nome) {
        return new TituloEmAberto(id, 0, TipoTitulo.RECEBER, new BigDecimal(valor), vencimento, "Receita de vendas",
                List.of(nome));
    }

    private static TituloEmAberto pagar(long id, String valor, LocalDate vencimento, String nome) {
        return new TituloEmAberto(id, 0, TipoTitulo.PAGAR, new BigDecimal(valor), vencimento, "Despesas", List.of(nome));
    }
}
