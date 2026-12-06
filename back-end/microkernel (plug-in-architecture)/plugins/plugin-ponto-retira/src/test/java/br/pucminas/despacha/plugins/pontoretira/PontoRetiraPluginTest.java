package br.pucminas.despacha.plugins.pontoretira;

import br.pucminas.despacha.spi.Atende;
import br.pucminas.despacha.spi.ConfiguracaoInvalidaException;
import br.pucminas.despacha.spi.Modalidade;
import br.pucminas.despacha.spi.NaoAtende;
import br.pucminas.despacha.spi.OpcaoOferecida;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static br.pucminas.despacha.spi.testes.Exemplos.BELO_HORIZONTE;
import static br.pucminas.despacha.spi.testes.Exemplos.CAIXA_GRANDE;
import static br.pucminas.despacha.spi.testes.Exemplos.KIT_PRESENTES;
import static br.pucminas.despacha.spi.testes.Exemplos.MONTES_CLAROS;
import static br.pucminas.despacha.spi.testes.Exemplos.SALVADOR;
import static br.pucminas.despacha.spi.testes.Exemplos.deBeloHorizonte;
import static br.pucminas.despacha.spi.testes.Exemplos.pacote;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PontoRetiraPluginTest {

    /** Section 10.3: cities with a pickup point in the example store. */
    static final Map<String, String> CONFIGURACAO =
            Map.of("cidadesComPonto", "Belo Horizonte/MG; Salvador/BA; Vitória/ES; Rio de Janeiro/RJ");

    private final PontoRetiraPlugin plugin = new PontoRetiraPlugin();

    @Test
    void salvadorEmOutraUfComUmQuiloExcedente() {
        assertThat(plugin.cotar(deBeloHorizonte(SALVADOR, KIT_PRESENTES), CONFIGURACAO)).isEqualTo(Atende.com(
                new OpcaoOferecida("Retirada", Modalidade.RETIRADA, new BigDecimal("21.40"), 7)));
    }

    @Test
    void mesmaUfSemExcedente() {
        Atende atende = (Atende) plugin.cotar(deBeloHorizonte(BELO_HORIZONTE, pacote(20, 10, 10, "0.80", "1.00")),
                CONFIGURACAO);

        assertThat(atende.opcoes().getFirst().preco()).isEqualByComparingTo("12.90");
        assertThat(atende.opcoes().getFirst().prazoDiasUteis()).isEqualTo(4);
    }

    @Test
    void naoAtendeQuandoASomaDasDimensoesPassaDe90() { // T11
        assertThat(plugin.cotar(deBeloHorizonte(MONTES_CLAROS, CAIXA_GRANDE), CONFIGURACAO))
                .isEqualTo(new NaoAtende("Soma das dimensões (100 cm) acima de 90 cm"));
    }

    @Test
    void naoAtendeCidadeSemPonto() { // T12
        assertThat(plugin.cotar(deBeloHorizonte(MONTES_CLAROS, KIT_PRESENTES), CONFIGURACAO))
                .isEqualTo(new NaoAtende("Sem ponto de retirada em Montes Claros/MG"));
    }

    @Test
    void verificaNaOrdemMaiorLadoSomaEPeso() {
        assertThat(plugin.cotar(deBeloHorizonte(SALVADOR, pacote(41, 60, 10, "1.00", "4.50")), CONFIGURACAO))
                .isEqualTo(new NaoAtende("Maior lado (60 cm) acima de 40 cm"));
        assertThat(plugin.cotar(deBeloHorizonte(SALVADOR, pacote(30, 30, 20, "6.00", "6.00")), CONFIGURACAO))
                .isEqualTo(new NaoAtende("Peso taxado (6.00 kg) acima de 5 kg"));
    }

    @Test
    void comparaCidadesSemAcentoESemCaixa() {
        var resultado = plugin.cotar(deBeloHorizonte(SALVADOR, KIT_PRESENTES), Map.of("cidadesComPonto", "salvador/ba"));

        assertThat(resultado).isInstanceOf(Atende.class);
    }

    @Test
    void recusaCidadeSemUf() {
        assertThatThrownBy(() -> plugin.validarConfiguracao(Map.of("cidadesComPonto", "Salvador")))
                .isInstanceOf(ConfiguracaoInvalidaException.class)
                .hasMessageContaining("Cidade/UF");
    }
}
