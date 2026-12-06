package br.pucminas.despacha.nucleo.envio;

import br.pucminas.despacha.nucleo.Cenario;
import br.pucminas.despacha.nucleo.PluginFalso;
import br.pucminas.despacha.nucleo.dominio.Cotacao;
import br.pucminas.despacha.nucleo.dominio.Envio;
import br.pucminas.despacha.nucleo.dominio.ModalidadeGratis;
import br.pucminas.despacha.nucleo.dominio.OpcaoFrete;
import br.pucminas.despacha.nucleo.dominio.StatusEnvio;
import br.pucminas.despacha.nucleo.erros.CotacaoExpiradaException;
import br.pucminas.despacha.nucleo.erros.CotacaoJaUtilizadaException;
import br.pucminas.despacha.nucleo.erros.EnvioJaCanceladoException;
import br.pucminas.despacha.nucleo.erros.RecursoNaoEncontradoException;
import br.pucminas.despacha.nucleo.erros.TransportadoraIndisponivelException;
import br.pucminas.despacha.spi.PedidoEnvio;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

import static br.pucminas.despacha.nucleo.Cenario.kitParaSalvador;
import static br.pucminas.despacha.spi.Modalidade.DOMICILIO;
import static br.pucminas.despacha.spi.Modalidade.RETIRADA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ServicoEnvioTest {

    private final PluginFalso economico = PluginFalso.com("economico", "Econômica").atende("Econômico", DOMICILIO, "27.50", 5);
    private final PluginFalso retirada = PluginFalso.com("retirada", "Retirada").atende("Retirada", RETIRADA, "21.40", 7);

    @Test
    void oMesmoPluginQueOfereceuCriaOEnvioPeloPrecoDaCotacao() {
        try (Cenario cenario = new Cenario(economico, retirada).comFreteGratis("200.00", ModalidadeGratis.DOMICILIO)) {
            Cotacao cotacao = cenario.cotacoes.cotar(cenario.lojaId, kitParaSalvador());
            OpcaoFrete gratis = opcaoDe(cotacao, "economico");

            Envio envio = cenario.envios.criar(cotacao.id(), gratis.id(), "FI-10452");

            assertThat(envio.status()).isEqualTo(StatusEnvio.CRIADO);
            assertThat(envio.codigoRastreio()).isEqualTo("ECONOMICO-" + envio.id());
            assertThat(envio.opcao()).isEqualTo(gratis);
            assertThat(retirada.envios).isEmpty();
            PedidoEnvio pedido = economico.envios.getFirst();
            assertThat(pedido.precoCobrado()).isEqualByComparingTo("0.00");
            assertThat(pedido.data()).isEqualTo(LocalDate.of(2026, 12, 6));
            assertThat(pedido.destino().cidade()).isEqualTo("Salvador");
            assertThat(cenario.envios.buscar(envio.id())).isEqualTo(envio);
        }
    }

    @Test
    void cotacaoDeTrintaEUmMinutosNaoGeraEnvio() { // T25
        try (Cenario cenario = new Cenario(economico)) {
            Cotacao cotacao = cenario.cotacoes.cotar(cenario.lojaId, kitParaSalvador());
            cenario.relogio.avancar(Duration.ofMinutes(31));

            assertThatThrownBy(() -> cenario.envios.criar(cotacao.id(), cotacao.opcoes().getFirst().id(), "FI-1"))
                    .isInstanceOf(CotacaoExpiradaException.class);
            assertThat(economico.envios).isEmpty();
        }
    }

    @Test
    void segundoEnvioParaAMesmaCotacaoERecusado() { // T26
        try (Cenario cenario = new Cenario(economico, retirada)) {
            Cotacao cotacao = cenario.cotacoes.cotar(cenario.lojaId, kitParaSalvador());
            cenario.envios.criar(cotacao.id(), opcaoDe(cotacao, "economico").id(), "FI-1");

            assertThatThrownBy(() -> cenario.envios.criar(cotacao.id(), opcaoDe(cotacao, "retirada").id(), "FI-2"))
                    .isInstanceOf(CotacaoJaUtilizadaException.class);
            assertThat(retirada.envios).isEmpty();
        }
    }

    @Test
    void quemPerdeACorridaDesfazOEnvioNaTransportadora() {
        try (Cenario cenario = new Cenario(economico)) {
            Cotacao cotacao = cenario.cotacoes.cotar(cenario.lojaId, kitParaSalvador());
            cenario.repositorios.envios.proximoPerdeACorrida = true;

            assertThatThrownBy(() -> cenario.envios.criar(cotacao.id(), cotacao.opcoes().getFirst().id(), "FI-1"))
                    .isInstanceOf(CotacaoJaUtilizadaException.class);
            assertThat(economico.cancelados).hasSize(1);
        }
    }

    @Test
    void falhaDoPluginAoCriarOEnvioViraTransportadoraIndisponivel() {
        economico.falhaAoCriarEnvio(new IllegalStateException("timeout no SOAP"));
        try (Cenario cenario = new Cenario(economico)) {
            Cotacao cotacao = cenario.cotacoes.cotar(cenario.lojaId, kitParaSalvador());

            assertThatThrownBy(() -> cenario.envios.criar(cotacao.id(), cotacao.opcoes().getFirst().id(), "FI-1"))
                    .isInstanceOf(TransportadoraIndisponivelException.class)
                    .hasMessage("Econômica não respondeu.");
        }
    }

    @Test
    void opcaoDeOutraCotacaoECotacaoInexistente() {
        try (Cenario cenario = new Cenario(economico)) {
            Cotacao cotacao = cenario.cotacoes.cotar(cenario.lojaId, kitParaSalvador());

            assertThatThrownBy(() -> cenario.envios.criar(cotacao.id(), 999_999, "FI-1"))
                    .isInstanceOf(RecursoNaoEncontradoException.class)
                    .hasMessage("A opção 999999 não pertence à cotação %d.".formatted(cotacao.id()));
            assertThatThrownBy(() -> cenario.envios.criar(999_999, 1, "FI-1")).isInstanceOf(RecursoNaoEncontradoException.class);
            assertThatThrownBy(() -> cenario.envios.buscar(999_999)).isInstanceOf(RecursoNaoEncontradoException.class);
        }
    }

    @Test
    void cancelaUmaVezSoNaTransportadora() {
        try (Cenario cenario = new Cenario(economico)) {
            Cotacao cotacao = cenario.cotacoes.cotar(cenario.lojaId, kitParaSalvador());
            Envio envio = cenario.envios.criar(cotacao.id(), cotacao.opcoes().getFirst().id(), "FI-1");
            cenario.relogio.avancar(Duration.ofMinutes(5));

            Envio cancelado = cenario.envios.cancelar(envio.id());

            assertThat(cancelado.status()).isEqualTo(StatusEnvio.CANCELADO);
            assertThat(cancelado.canceladoEm()).isEqualTo(Instant.parse("2026-12-06T14:35:00Z"));
            assertThat(economico.cancelados).containsExactly(envio.codigoRastreio());
            assertThatThrownBy(() -> cenario.envios.cancelar(envio.id())).isInstanceOf(EnvioJaCanceladoException.class);
        }
    }

    private static OpcaoFrete opcaoDe(Cotacao cotacao, String pluginId) {
        return cotacao.opcoes().stream().filter(opcao -> opcao.pluginId().equals(pluginId)).findFirst().orElseThrow();
    }

    @Test
    void precoCobradoEOFinalDaOpcao() {
        try (Cenario cenario = new Cenario(retirada)) {
            Cotacao cotacao = cenario.cotacoes.cotar(cenario.lojaId, kitParaSalvador());
            cenario.envios.criar(cotacao.id(), cotacao.opcoes().getFirst().id(), "FI-1");

            assertThat(retirada.envios.getFirst().precoCobrado()).isEqualTo(new BigDecimal("21.40"));
        }
    }
}
