package br.pucminas.despacha.plugins.rotapostal;

import br.pucminas.despacha.spi.Atende;
import br.pucminas.despacha.spi.ConfiguracaoInvalidaException;
import br.pucminas.despacha.spi.Local;
import br.pucminas.despacha.spi.Modalidade;
import br.pucminas.despacha.spi.NaoAtende;
import br.pucminas.despacha.spi.OpcaoOferecida;
import br.pucminas.despacha.spi.Pacote;
import br.pucminas.despacha.spi.PedidoEnvio;
import br.pucminas.despacha.spi.ResultadoCotacao;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import static br.pucminas.despacha.spi.testes.Exemplos.BELO_HORIZONTE;
import static br.pucminas.despacha.spi.testes.Exemplos.CAIXA_GRANDE;
import static br.pucminas.despacha.spi.testes.Exemplos.KIT_PRESENTES;
import static br.pucminas.despacha.spi.testes.Exemplos.MONTES_CLAROS;
import static br.pucminas.despacha.spi.testes.Exemplos.PORTO_ALEGRE;
import static br.pucminas.despacha.spi.testes.Exemplos.SALVADOR;
import static br.pucminas.despacha.spi.testes.Exemplos.deBeloHorizonte;
import static br.pucminas.despacha.spi.testes.Exemplos.pacote;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RotaPostalPluginTest {

    private final RotaPostalPlugin plugin = new RotaPostalPlugin();

    @Test
    void regionalParaBahiaNaFaixaDeDoisQuilos() { // T06
        assertThat(opcao(cotar(SALVADOR, KIT_PRESENTES)))
                .isEqualTo(new OpcaoOferecida("Econômico", Modalidade.DOMICILIO, new BigDecimal("27.50"), 5));
    }

    @Test
    void localParaOInteriorComAcrescimoDeDoisDias() { // T07
        OpcaoOferecida opcao = opcao(cotar(MONTES_CLAROS, CAIXA_GRANDE));

        assertThat(opcao.preco()).isEqualByComparingTo("39.90");
        assertThat(opcao.prazoDiasUteis()).isEqualTo(5);
    }

    @Test
    void nacionalAcimaDeDezQuilosCobraOQuiloAdicional() { // T08
        OpcaoOferecida opcao = opcao(cotar(PORTO_ALEGRE, pacote(50, 40, 30, "12.00", "12.00")));

        assertThat(opcao.preco()).isEqualByComparingTo("99.90");
        assertThat(opcao.prazoDiasUteis()).isEqualTo(8);
    }

    @Test
    void quiloAdicionalComecadoECobradoInteiro() {
        assertThat(opcao(cotar(PORTO_ALEGRE, pacote(50, 40, 30, "10.50", "10.50"))).preco()).isEqualByComparingTo("92.40");
    }

    @Test
    void limitesDaFaixaSaoInclusivos() {
        assertThat(opcao(cotar(MONTES_CLAROS, pacote(10, 10, 10, "1.00", "1.00"))).preco()).isEqualByComparingTo("15.90");
        assertThat(opcao(cotar(MONTES_CLAROS, pacote(10, 10, 10, "1.50", "1.50"))).preco()).isEqualByComparingTo("18.90");
    }

    @Test
    void naoAtendePacoteForaDosProprios() {
        assertThat(cotar(SALVADOR, pacote(101, 10, 10, "1.00", "1.00")))
                .isEqualTo(new NaoAtende("Maior lado (101 cm) acima de 100 cm"));
        assertThat(cotar(SALVADOR, pacote(100, 60, 60, "1.00", "60.00")))
                .isEqualTo(new NaoAtende("Peso taxado (60.00 kg) acima de 30 kg"));
        assertThat(cotar(SALVADOR, pacote(90, 60, 60, "30.00", "30.00")))
                .isEqualTo(new NaoAtende("Soma das dimensões (210 cm) acima de 200 cm"));
    }

    @Test
    void recusaConfiguracaoSemTabelaOuComTabelaIncompleta() { // T24 (plugin side)
        Map<String, String> semTabela = new HashMap<>(ConfiguracaoExemplo.LOJA_DE_MG);
        semTabela.remove("tabela.NACIONAL");
        assertThatThrownBy(() -> plugin.validarConfiguracao(semTabela))
                .isInstanceOf(ConfiguracaoInvalidaException.class)
                .hasMessage("O campo tabela.NACIONAL é obrigatório.");

        Map<String, String> incompleta = new HashMap<>(ConfiguracaoExemplo.LOJA_DE_MG);
        incompleta.put("tabela.LOCAL", "15.90;18.90");
        assertThatThrownBy(() -> plugin.validarConfiguracao(incompleta)).hasMessageContaining("5 valores");
    }

    @Test
    void geraCodigoDeRastreioComDataENumeroDoEnvio() {
        PedidoEnvio pedido = new PedidoEnvio(88, LocalDate.of(2026, 12, 6), "FI-10452", "Econômico",
                Modalidade.DOMICILIO, BELO_HORIZONTE, SALVADOR, KIT_PRESENTES, BigDecimal.ZERO);

        var envio = plugin.criarEnvio(pedido, ConfiguracaoExemplo.LOJA_DE_MG);

        assertThat(envio.codigoRastreio()).isEqualTo("RP2026120600088");
        assertThat(envio.etiqueta()).contains("FI-10452", "Salvador/BA");
        assertThatThrownBy(() -> plugin.cancelarEnvio("JE123", Map.of())).isInstanceOf(IllegalArgumentException.class);
    }

    private ResultadoCotacao cotar(Local destino, Pacote pacote) {
        return plugin.cotar(deBeloHorizonte(destino, pacote), ConfiguracaoExemplo.LOJA_DE_MG);
    }

    private static OpcaoOferecida opcao(ResultadoCotacao resultado) {
        assertThat(resultado).isInstanceOf(Atende.class);
        return ((Atende) resultado).opcoes().getFirst();
    }
}
