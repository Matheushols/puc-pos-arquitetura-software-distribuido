package br.pucminas.despacha.spi.testes;

import br.pucminas.despacha.spi.Atende;
import br.pucminas.despacha.spi.ConfiguracaoInvalidaException;
import br.pucminas.despacha.spi.Contrato;
import br.pucminas.despacha.spi.DescricaoPlugin;
import br.pucminas.despacha.spi.EnvioCriado;
import br.pucminas.despacha.spi.NaoAtende;
import br.pucminas.despacha.spi.OpcaoOferecida;
import br.pucminas.despacha.spi.PedidoCotacao;
import br.pucminas.despacha.spi.PedidoEnvio;
import br.pucminas.despacha.spi.PluginTransportadora;
import br.pucminas.despacha.spi.ResultadoCotacao;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Common contract battery (section 18.1): every plugin module extends this class in its tests
 * and so proves it honours contract 1.x using nothing but {@code despacha-spi}.
 */
public abstract class ContratoPluginTest {

    /** A fresh instance of the plugin under test. */
    protected abstract PluginTransportadora plugin();

    /** A configuration the plugin must accept. */
    protected abstract Map<String, String> configuracaoValida();

    /** Requests covering both outcomes of the plugin; at least one of them must be served. */
    protected abstract List<PedidoCotacao> pedidosDeExemplo();

    @Test
    void descreveSeComIdentidadeEContratoCompativel() {
        DescricaoPlugin descricao = plugin().descrever();

        assertThat(descricao.id()).matches("[a-z0-9]+(-[a-z0-9]+)*");
        assertThat(Contrato.versaoMaior(descricao.versaoContrato())).isEqualTo(Contrato.versaoMaior(Contrato.VERSAO));
        assertThat(descricao.esquemaConfiguracao()).allSatisfy(campo -> assertThat(campo.nome()).isNotBlank());
    }

    @Test
    void aceitaAConfiguracaoValidaERecusaAVaziaComMensagem() {
        plugin().validarConfiguracao(configuracaoValida());

        assertThatThrownBy(() -> plugin().validarConfiguracao(Map.of()))
                .isInstanceOf(ConfiguracaoInvalidaException.class)
                .hasMessageMatching("(?s).*\\S.*");
    }

    @Test
    void cotarNaoTemEfeitoColateral() {
        PluginTransportadora plugin = plugin();
        Map<String, String> configuracao = Map.copyOf(configuracaoValida());

        for (PedidoCotacao pedido : pedidosDeExemplo()) {
            ResultadoCotacao primeira = plugin.cotar(pedido, configuracao);
            ResultadoCotacao segunda = plugin.cotar(pedido, configuracao);
            assertThat(segunda).isEqualTo(primeira);
        }
        assertThat(configuracao).isEqualTo(configuracaoValida());
    }

    @Test
    void respondeComPrecoNaoNegativoPrazoPositivoOuMotivo() {
        List<ResultadoCotacao> resultados = pedidosDeExemplo().stream()
                .map(pedido -> plugin().cotar(pedido, configuracaoValida()))
                .toList();

        assertThat(resultados).anySatisfy(resultado -> assertThat(resultado).isInstanceOf(Atende.class));
        for (ResultadoCotacao resultado : resultados) {
            switch (resultado) {
                case Atende atende -> assertThat(atende.opcoes()).isNotEmpty().allSatisfy(this::opcaoValida);
                case NaoAtende naoAtende -> assertThat(naoAtende.motivo()).isNotBlank();
            }
        }
    }

    @Test
    void criaECancelaOEnvioDeUmaOpcaoOferecida() {
        PedidoCotacao pedido = pedidosDeExemplo().stream()
                .filter(exemplo -> plugin().cotar(exemplo, configuracaoValida()) instanceof Atende)
                .findFirst().orElseThrow();
        OpcaoOferecida opcao = ((Atende) plugin().cotar(pedido, configuracaoValida())).opcoes().getFirst();
        PedidoEnvio pedidoEnvio = new PedidoEnvio(88, LocalDate.of(2026, 12, 6), "PEDIDO-1", opcao.servico(),
                opcao.modalidade(), pedido.origem(), pedido.destino(), pedido.pacote(), opcao.preco());

        EnvioCriado envio = plugin().criarEnvio(pedidoEnvio, configuracaoValida());

        assertThat(envio.codigoRastreio()).isNotBlank();
        assertThat(envio.etiqueta()).isNotBlank().contains("PEDIDO-1");
        plugin().cancelarEnvio(envio.codigoRastreio(), configuracaoValida());
    }

    private void opcaoValida(OpcaoOferecida opcao) {
        assertThat(opcao.servico()).isNotBlank();
        assertThat(opcao.modalidade()).isNotNull();
        assertThat(opcao.preco()).isNotNegative();
        assertThat(opcao.prazoDiasUteis()).isPositive();
    }
}
