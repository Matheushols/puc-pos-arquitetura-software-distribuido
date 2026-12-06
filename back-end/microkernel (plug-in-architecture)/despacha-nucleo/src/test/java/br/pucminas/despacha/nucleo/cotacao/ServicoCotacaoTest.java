package br.pucminas.despacha.nucleo.cotacao;

import br.pucminas.despacha.nucleo.Cenario;
import br.pucminas.despacha.nucleo.PluginFalso;
import br.pucminas.despacha.nucleo.dominio.Cotacao;
import br.pucminas.despacha.nucleo.dominio.Destaque;
import br.pucminas.despacha.nucleo.dominio.ModalidadeGratis;
import br.pucminas.despacha.nucleo.dominio.OpcaoFrete;
import br.pucminas.despacha.nucleo.dominio.ResultadoPlugin;
import br.pucminas.despacha.nucleo.dominio.StatusResultado;
import br.pucminas.despacha.nucleo.erros.CepNaoEncontradoException;
import br.pucminas.despacha.nucleo.erros.LojaSemTransportadorasException;
import br.pucminas.despacha.nucleo.erros.NenhumaTransportadoraAtendeException;
import br.pucminas.despacha.nucleo.erros.PacoteForaDosLimitesException;
import br.pucminas.despacha.nucleo.erros.RecursoNaoEncontradoException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

import static br.pucminas.despacha.nucleo.Cenario.kitParaSalvador;
import static br.pucminas.despacha.spi.Modalidade.DOMICILIO;
import static br.pucminas.despacha.spi.Modalidade.RETIRADA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The quote flow with fake plugins that are slow, broken, invalid or never serve (section 18.1). */
class ServicoCotacaoTest {

    private final PluginFalso economico = PluginFalso.com("economico", "Econômica").atende("Econômico", DOMICILIO, "27.50", 5);
    private final PluginFalso expresso = PluginFalso.com("expresso", "Expressa").atende("Expresso", DOMICILIO, "66.92", 2);
    private final PluginFalso retirada = PluginFalso.com("retirada", "Retirada").atende("Retirada", RETIRADA, "21.40", 7);

    @Test
    void cotaComTodosOsPluginsAplicaAsRegrasEGrava() {
        try (Cenario cenario = new Cenario(economico, expresso, retirada).comFreteGratis("200.00", ModalidadeGratis.DOMICILIO)) {
            Cotacao cotacao = cenario.cotacoes.cotar(cenario.lojaId, kitParaSalvador());

            assertThat(cotacao.id()).isNotNull();
            assertThat(cotacao.pacote().pesoTaxadoKg()).isEqualTo(new BigDecimal("2.00"));
            assertThat(cotacao.pesoCubadoKg()).isEqualTo(new BigDecimal("1.50"));
            assertThat(cotacao.destino().cidade()).isEqualTo("Salvador");
            assertThat(cotacao.origem().cidade()).isEqualTo("Belo Horizonte");
            assertThat(cotacao.expiraEm()).isEqualTo(Instant.parse("2026-12-06T15:00:00Z"));
            assertThat(cotacao.opcoes()).extracting(OpcaoFrete::pluginId).containsExactly("economico", "retirada", "expresso");
            assertThat(cotacao.opcoes().getFirst().gratis()).isTrue();
            assertThat(cotacao.opcoes().getFirst().destaques()).containsExactly(Destaque.MAIS_BARATA);
            assertThat(cotacao.opcoes().getLast().destaques()).containsExactly(Destaque.MAIS_RAPIDA);
            assertThat(cotacao.resultados()).extracting(ResultadoPlugin::status).containsOnly(StatusResultado.ATENDE);
            assertThat(cotacao.avisos()).isEmpty();
            assertThat(cenario.cotacoes.buscar(cotacao.id())).isEqualTo(cotacao);
        }
    }

    @Test
    void pluginLentoFicaDeForaEACotacaoNaoPassaDeDoisSegundosEMeio() { // T17
        PluginFalso lento = PluginFalso.com("lento", "Lenta").atende("Expresso", DOMICILIO, "10.00", 1)
                .demora(Duration.ofSeconds(3));
        try (Cenario cenario = new Cenario(economico, lento)) {
            long inicio = System.nanoTime();
            Cotacao cotacao = cenario.cotacoes.cotar(cenario.lojaId, kitParaSalvador());
            Duration duracao = Duration.ofNanos(System.nanoTime() - inicio);

            assertThat(duracao).isLessThan(Duration.ofMillis(2500));
            assertThat(cotacao.resultados()).contains(new ResultadoPlugin("lento", StatusResultado.TEMPO_ESGOTADO,
                    "Lenta não respondeu a tempo e ficou fora desta cotação.", 2000));
            assertThat(cotacao.opcoes()).extracting(OpcaoFrete::pluginId).containsExactly("economico");
            assertThat(cotacao.avisos()).containsExactly("Lenta não respondeu a tempo e ficou fora desta cotação.");
        }
    }

    @Test
    void pluginQueLancaExcecaoFicaDeForaSemDetalheTecnico() { // T18
        PluginFalso quebrado = PluginFalso.com("quebrado", "Quebrada")
                .lanca(new IllegalStateException("NullPointer na linha 42 do parser"));
        try (Cenario cenario = new Cenario(economico, quebrado, retirada)) {
            Cotacao cotacao = cenario.cotacoes.cotar(cenario.lojaId, kitParaSalvador());

            assertThat(cotacao.opcoes()).extracting(OpcaoFrete::pluginId).containsExactly("retirada", "economico");
            assertThat(cotacao.resultados()).filteredOn(r -> r.pluginId().equals("quebrado"))
                    .extracting(ResultadoPlugin::status).containsExactly(StatusResultado.FALHOU);
            assertThat(cotacao.avisos()).containsExactly("Quebrada falhou e ficou fora desta cotação.");
            assertThat(String.join(" ", cotacao.avisos())).doesNotContain("NullPointer");
        }
    }

    @Test
    void cincoFalhasSeguidasSuspendemOPluginQueDeixaDeSerChamado() { // T19
        PluginFalso quebrado = PluginFalso.com("quebrado", "Quebrada").lanca(new IllegalStateException("fora do ar"));
        try (Cenario cenario = new Cenario(economico, quebrado)) {
            for (int i = 0; i < 5; i++) {
                cenario.cotacoes.cotar(cenario.lojaId, kitParaSalvador());
            }

            Cotacao cotacao = cenario.cotacoes.cotar(cenario.lojaId, kitParaSalvador());

            assertThat(quebrado.cotacoesRecebidas()).isEqualTo(5);
            assertThat(cotacao.resultados()).filteredOn(r -> r.pluginId().equals("quebrado"))
                    .extracting(ResultadoPlugin::status).containsExactly(StatusResultado.SUSPENSO);
            assertThat(cotacao.avisos()).containsExactly("Quebrada está suspensa por falhas seguidas e ficou fora desta cotação.");

            cenario.relogio.avancar(Duration.ofSeconds(60));
            cenario.cotacoes.cotar(cenario.lojaId, kitParaSalvador());
            assertThat(quebrado.cotacoesRecebidas()).isEqualTo(6);
        }
    }

    @Test
    void opcaoComPrecoNegativoEDescartadaEOPluginSemOpcaoValidaFicaComoFalha() { // T20
        PluginFalso defeituoso = PluginFalso.com("defeituoso", "Defeituosa").atende("Grátis demais", DOMICILIO, "-5.00", 3);
        try (Cenario cenario = new Cenario(economico, defeituoso)) {
            Cotacao cotacao = cenario.cotacoes.cotar(cenario.lojaId, kitParaSalvador());

            assertThat(cotacao.opcoes()).extracting(OpcaoFrete::pluginId).containsExactly("economico");
            assertThat(cotacao.avisos()).containsExactly("Defeituosa devolveu uma resposta inválida e ficou fora desta cotação.");
        }
    }

    @Test
    void nenhumPluginAtendeEOErroTrazOMotivoDeCada() { // T21
        PluginFalso capitais = PluginFalso.com("capitais", "Capitais").naoAtende("Destino não é capital");
        PluginFalso pequenos = PluginFalso.com("pequenos", "Pequenos").naoAtende("Soma das dimensões (100 cm) acima de 90 cm");
        try (Cenario cenario = new Cenario(capitais, pequenos)) {
            assertThatThrownBy(() -> cenario.cotacoes.cotar(cenario.lojaId, kitParaSalvador()))
                    .isInstanceOf(NenhumaTransportadoraAtendeException.class)
                    .extracting(erro -> ((NenhumaTransportadoraAtendeException) erro).motivos())
                    .asList()
                    .containsExactly("Capitais: Destino não é capital",
                            "Pequenos: Soma das dimensões (100 cm) acima de 90 cm");
        }
    }

    @Test
    void pacoteForaDosLimitesNaoChamaNenhumPlugin() { // T04
        try (Cenario cenario = new Cenario(economico)) {
            SolicitacaoCotacao pesada = new SolicitacaoCotacao("40140110", BigDecimal.TEN, 30, 20, 15, new BigDecimal("31"));

            assertThatThrownBy(() -> cenario.cotacoes.cotar(cenario.lojaId, pesada))
                    .isInstanceOf(PacoteForaDosLimitesException.class);
            assertThat(economico.cotacoesRecebidas()).isZero();
        }
    }

    @Test
    void cepDesconhecidoLojaSemPluginsELojaInexistente() { // T05
        try (Cenario cenario = new Cenario(economico)) {
            SolicitacaoCotacao semFaixa = new SolicitacaoCotacao("99999999", BigDecimal.TEN, 30, 20, 15, BigDecimal.ONE);
            assertThatThrownBy(() -> cenario.cotacoes.cotar(cenario.lojaId, semFaixa))
                    .isInstanceOf(CepNaoEncontradoException.class);
            assertThatThrownBy(() -> cenario.cotacoes.cotar(999, kitParaSalvador()))
                    .isInstanceOf(RecursoNaoEncontradoException.class);
            assertThatThrownBy(() -> cenario.cotacoes.buscar(999)).isInstanceOf(RecursoNaoEncontradoException.class);

            cenario.lojas.desativarPlugin(cenario.lojaId, "economico");
            assertThatThrownBy(() -> cenario.cotacoes.cotar(cenario.lojaId, kitParaSalvador()))
                    .isInstanceOf(LojaSemTransportadorasException.class);
        }
    }

    @Test
    void motivoLongoOuVazioDoPluginENormalizado() {
        PluginFalso prolixo = PluginFalso.com("prolixo", "Prolixa").naoAtende("x".repeat(400));
        PluginFalso calado = PluginFalso.com("calado", "Calada").naoAtende(" ");
        try (Cenario cenario = new Cenario(economico, prolixo, calado)) {
            Cotacao cotacao = cenario.cotacoes.cotar(cenario.lojaId, kitParaSalvador());

            assertThat(cotacao.resultados()).extracting(ResultadoPlugin::motivo).containsExactly(null, "x".repeat(255), "Não atende");
        }
    }
}
