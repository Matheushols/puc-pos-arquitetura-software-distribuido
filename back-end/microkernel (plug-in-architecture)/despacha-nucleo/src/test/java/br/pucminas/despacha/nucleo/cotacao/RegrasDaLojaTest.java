package br.pucminas.despacha.nucleo.cotacao;

import br.pucminas.despacha.nucleo.dominio.Destaque;
import br.pucminas.despacha.nucleo.dominio.ModalidadeGratis;
import br.pucminas.despacha.nucleo.dominio.OpcaoFrete;
import br.pucminas.despacha.nucleo.dominio.RegraFreteGratis;
import br.pucminas.despacha.spi.Modalidade;
import br.pucminas.despacha.spi.OpcaoOferecida;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** RN12 to RN15: validation, free shipping, ordering and tags, all without plugins. */
class RegrasDaLojaTest {

    private static final OpcaoFrete ROTA_POSTAL = opcao("rota-postal", "Rota Postal", Modalidade.DOMICILIO, "27.50", 5);
    private static final OpcaoFrete JATO_EXPRESSO = opcao("jato-expresso", "Jato Expresso", Modalidade.DOMICILIO, "66.92", 2);
    private static final OpcaoFrete PONTO_RETIRA = opcao("ponto-retira", "Ponto Retira", Modalidade.RETIRADA, "21.40", 7);
    private static final List<OpcaoFrete> COTACAO_A = List.of(ROTA_POSTAL, JATO_EXPRESSO, PONTO_RETIRA);

    private final AplicadorFreteGratis freteGratis = new AplicadorFreteGratis();
    private final OrdenadorOpcoes ordenador = new OrdenadorOpcoes();
    private final MarcadorDestaques destaques = new MarcadorDestaques();

    @Test
    void gratisVaiParaADomicilioMaisBarataMesmoComRetiradaMaisBarata() { // T13
        List<OpcaoFrete> resultado = freteGratis.aplicar(COTACAO_A, regra("200.00", ModalidadeGratis.DOMICILIO),
                new BigDecimal("249.90"));

        OpcaoFrete gratis = resultado.getFirst();
        assertThat(gratis.pluginId()).isEqualTo("rota-postal");
        assertThat(gratis.gratis()).isTrue();
        assertThat(gratis.precoFinal()).isEqualTo(new BigDecimal("0.00"));
        assertThat(gratis.precoOriginal()).isEqualTo(new BigDecimal("27.50"));
        assertThat(resultado).filteredOn(OpcaoFrete::gratis).hasSize(1);
    }

    @Test
    void regraQualquerDaGratisParaAMaisBarataDeTodas() { // T14
        List<OpcaoFrete> resultado = freteGratis.aplicar(COTACAO_A, regra("200.00", ModalidadeGratis.QUALQUER),
                new BigDecimal("249.90"));

        assertThat(resultado).filteredOn(OpcaoFrete::gratis).extracting(OpcaoFrete::pluginId).containsExactly("ponto-retira");
    }

    @Test
    void pedidoAbaixoDoMinimoNaoGanhaFreteGratis() { // T15
        assertThat(freteGratis.aplicar(COTACAO_A, regra("200.00", ModalidadeGratis.QUALQUER), new BigDecimal("199.99")))
                .isEqualTo(COTACAO_A);
        assertThat(freteGratis.aplicar(COTACAO_A, Optional.empty(), new BigDecimal("999")))
                .isEqualTo(COTACAO_A);
        assertThat(freteGratis.aplicar(List.of(PONTO_RETIRA), regra("1.00", ModalidadeGratis.DOMICILIO), BigDecimal.TEN))
                .containsExactly(PONTO_RETIRA);
    }

    @Test
    void regraInativaNaoValeNada() {
        var inativa = Optional.of(new RegraFreteGratis(BigDecimal.ONE, ModalidadeGratis.QUALQUER, false));
        assertThat(freteGratis.aplicar(COTACAO_A, inativa, BigDecimal.TEN)).isEqualTo(COTACAO_A);
    }

    @Test
    void desempataPorPrazoEDepoisPeloNome() { // T16
        OpcaoFrete lenta = opcao("a", "Alfa", Modalidade.DOMICILIO, "20.00", 6);
        OpcaoFrete rapida = opcao("z", "Zeta", Modalidade.DOMICILIO, "20.00", 3);
        OpcaoFrete mesmoPrazo = opcao("b", "Beta", Modalidade.DOMICILIO, "20.00", 3);

        List<OpcaoFrete> ordenadas = ordenador.ordenar(List.of(lenta, rapida, mesmoPrazo));

        assertThat(ordenadas).extracting(OpcaoFrete::transportadora).containsExactly("Beta", "Zeta", "Alfa");
        assertThat(ordenadas).extracting(OpcaoFrete::posicao).containsExactly(1, 2, 3);
    }

    @Test
    void destacaAMaisBarataEAMaisRapidaDaCotacaoA() {
        List<OpcaoFrete> opcoes = freteGratis.aplicar(COTACAO_A, regra("200.00", ModalidadeGratis.DOMICILIO),
                new BigDecimal("249.90"));

        List<OpcaoFrete> marcadas = destaques.marcar(ordenador.ordenar(opcoes));

        assertThat(marcadas).extracting(OpcaoFrete::transportadora)
                .containsExactly("Rota Postal", "Ponto Retira", "Jato Expresso");
        assertThat(marcadas).extracting(OpcaoFrete::destaques)
                .containsExactly(Set.of(Destaque.MAIS_BARATA), Set.of(), Set.of(Destaque.MAIS_RAPIDA));
    }

    @Test
    void umaOpcaoPodeTerOsDoisDestaquesEEmpateFicaComAPrimeira() {
        List<OpcaoFrete> unica = destaques.marcar(ordenador.ordenar(List.of(ROTA_POSTAL)));
        assertThat(unica.getFirst().destaques()).containsExactlyInAnyOrder(Destaque.MAIS_BARATA, Destaque.MAIS_RAPIDA);

        List<OpcaoFrete> empate = destaques.marcar(ordenador.ordenar(List.of(
                opcao("b", "Beta", Modalidade.DOMICILIO, "30.00", 2), opcao("a", "Alfa", Modalidade.DOMICILIO, "10.00", 2))));
        assertThat(empate.getFirst().destaques()).containsExactlyInAnyOrder(Destaque.MAIS_BARATA, Destaque.MAIS_RAPIDA);
        assertThat(empate.getLast().destaques()).isEmpty();
        assertThat(destaques.marcar(List.of())).isEmpty();
    }

    @Test
    void descartaOpcaoComPrecoNegativoOuPrazoMenorQueUm() { // T20
        List<OpcaoFrete> validas = new ValidadorOpcoes().validar("x", "X", List.of(
                new OpcaoOferecida("Ruim", Modalidade.DOMICILIO, new BigDecimal("-1"), 3),
                new OpcaoOferecida("Sem prazo", Modalidade.DOMICILIO, BigDecimal.TEN, 0),
                new OpcaoOferecida("Sem preço", Modalidade.DOMICILIO, null, 3),
                new OpcaoOferecida("Boa", Modalidade.DOMICILIO, new BigDecimal("12.5"), 3)));

        assertThat(validas).extracting(OpcaoFrete::servico).containsExactly("Boa");
        assertThat(validas.getFirst().precoFinal()).isEqualTo(new BigDecimal("12.50"));
    }

    private static Optional<RegraFreteGratis> regra(String minimo, ModalidadeGratis modalidade) {
        return Optional.of(new RegraFreteGratis(new BigDecimal(minimo), modalidade, true));
    }

    private static OpcaoFrete opcao(String id, String nome, Modalidade modalidade, String preco, int prazo) {
        return OpcaoFrete.oferecida(id, nome, "Serviço", modalidade, new BigDecimal(preco), prazo);
    }
}
