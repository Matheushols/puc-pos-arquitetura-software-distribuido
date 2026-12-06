package br.pucminas.despacha.plugins.jatoexpresso;

import br.pucminas.despacha.spi.Atende;
import br.pucminas.despacha.spi.ConfiguracaoInvalidaException;
import br.pucminas.despacha.spi.Modalidade;
import br.pucminas.despacha.spi.NaoAtende;
import br.pucminas.despacha.spi.OpcaoOferecida;
import br.pucminas.despacha.spi.ResultadoCotacao;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import static br.pucminas.despacha.spi.testes.Exemplos.BELO_HORIZONTE;
import static br.pucminas.despacha.spi.testes.Exemplos.CAIXA_GRANDE;
import static br.pucminas.despacha.spi.testes.Exemplos.KIT_PRESENTES;
import static br.pucminas.despacha.spi.testes.Exemplos.MONTES_CLAROS;
import static br.pucminas.despacha.spi.testes.Exemplos.SALVADOR;
import static br.pucminas.despacha.spi.testes.Exemplos.SAO_PAULO;
import static br.pucminas.despacha.spi.testes.Exemplos.deBeloHorizonte;
import static br.pucminas.despacha.spi.testes.Exemplos.pacote;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JatoExpressoPluginTest {

    /** Section 19. */
    static final Map<String, String> CONFIGURACAO = Map.of("taxaBase", "18.00", "valorPorKm", "0.035",
            "valorPorKg", "2.50", "fatorRodoviario", "1.3", "pesoMaximoKg", "10", "kmPorDiaUtil", "800");

    private final JatoExpressoPlugin plugin = new JatoExpressoPlugin();

    @Test
    void distanciaDeBeloHorizonteASalvador() {
        CalculadoraDistancia calculadora = new CalculadoraDistancia();

        assertThat(calculadora.linhaRetaKm(BELO_HORIZONTE, SALVADOR)).isEqualByComparingTo("965.20");
        assertThat(calculadora.estradaKm(BELO_HORIZONTE, SALVADOR, new BigDecimal("1.3"))).isEqualByComparingTo("1254.76");
    }

    @Test
    void beloHorizonteParaSalvadorComDoisQuilos() { // T09
        ResultadoCotacao resultado = plugin.cotar(deBeloHorizonte(SALVADOR, KIT_PRESENTES), CONFIGURACAO);

        assertThat(resultado).isEqualTo(Atende.com(
                new OpcaoOferecida("Expresso", Modalidade.DOMICILIO, new BigDecimal("66.92"), 2)));
    }

    @Test
    void naoAtendeCidadeDoInterior() { // T10
        assertThat(plugin.cotar(deBeloHorizonte(MONTES_CLAROS, KIT_PRESENTES), CONFIGURACAO))
                .isEqualTo(new NaoAtende("Destino não é capital"));
    }

    @Test
    void naoAtendeAcimaDoPesoMaximoConfigurado() {
        assertThat(plugin.cotar(deBeloHorizonte(SALVADOR, pacote(50, 50, 30, "10.50", "12.50")), CONFIGURACAO))
                .isEqualTo(new NaoAtende("Peso taxado (12.50 kg) acima de 10 kg"));
        assertThat(plugin.cotar(deBeloHorizonte(SALVADOR, CAIXA_GRANDE), CONFIGURACAO)).isInstanceOf(Atende.class);
    }

    @Test
    void prazoMinimoDeUmDiaParaAMesmaCidade() {
        Atende atende = (Atende) plugin.cotar(deBeloHorizonte(BELO_HORIZONTE, KIT_PRESENTES), CONFIGURACAO);

        assertThat(atende.opcoes().getFirst().prazoDiasUteis()).isEqualTo(1);
        assertThat(atende.opcoes().getFirst().preco()).isEqualByComparingTo("23.00");
    }

    @Test
    void prazoCresceComADistancia() {
        Atende atende = (Atende) plugin.cotar(deBeloHorizonte(SAO_PAULO, KIT_PRESENTES), CONFIGURACAO);

        assertThat(atende.opcoes().getFirst().prazoDiasUteis()).isEqualTo(1);
    }

    @Test
    void recusaValoresAusentesOuNaoPositivos() {
        Map<String, String> configuracao = new HashMap<>(CONFIGURACAO);
        configuracao.put("valorPorKm", "0");
        assertThatThrownBy(() -> plugin.validarConfiguracao(configuracao))
                .isInstanceOf(ConfiguracaoInvalidaException.class)
                .hasMessage("O campo valorPorKm precisa ser maior que zero.");
    }
}
