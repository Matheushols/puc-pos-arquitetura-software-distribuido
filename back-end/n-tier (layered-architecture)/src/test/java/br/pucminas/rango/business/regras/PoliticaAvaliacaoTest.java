package br.pucminas.rango.business.regras;

import br.pucminas.rango.business.excecao.RegraNegocioException;
import br.pucminas.rango.model.AtorStatus;
import br.pucminas.rango.model.Pedido;
import br.pucminas.rango.model.StatusPedido;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.Duration;

import static br.pucminas.rango.DadosDeTeste.AGORA;
import static br.pucminas.rango.DadosDeTeste.ana;
import static br.pucminas.rango.DadosDeTeste.brasaBurger;
import static br.pucminas.rango.DadosDeTeste.pedidoSemItens;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PoliticaAvaliacaoTest {

    private static final Duration SETE_DIAS = Duration.ofDays(7);

    private final PoliticaAvaliacao politica = new PoliticaAvaliacao(SETE_DIAS);
    private Pedido pedido;

    @BeforeEach
    void preparar() {
        pedido = pedidoSemItens(ana(), brasaBurger());
        pedido.mudarStatus(StatusPedido.CRIADO, AtorStatus.CLIENTE, AGORA);
    }

    @Test
    void naoAvaliaPedidoQueAindaNaoFoiEntregue() { // T20
        assertThatThrownBy(() -> politica.validar(pedido, false, 5, null, AGORA))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Só pedidos entregues podem ser avaliados.");
    }

    @Test
    void naoAvaliaOMesmoPedidoDuasVezes() { // T21
        entregar();

        assertThatThrownBy(() -> politica.validar(pedido, true, 5, null, AGORA))
                .hasMessage("Este pedido já foi avaliado.");
    }

    @Test
    void aceitaAteSeteDiasDepoisDaEntrega() {
        entregar();

        assertThatCode(() -> politica.validar(pedido, false, 5, "ótimo", AGORA.plus(SETE_DIAS)))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> politica.validar(pedido, false, 5, null, AGORA.plus(SETE_DIAS).plusSeconds(1)))
                .hasMessage("O prazo de 7 dias para avaliar este pedido terminou.");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 6, -1})
    void notaPrecisaEstarEntreUmECinco(int nota) {
        entregar();

        assertThatThrownBy(() -> politica.validar(pedido, false, nota, null, AGORA))
                .isInstanceOf(RegraNegocioException.class);
    }

    @Test
    void comentarioTemNoMaximoQuinhentosCaracteres() {
        entregar();

        assertThatThrownBy(() -> politica.validar(pedido, false, 4, "x".repeat(501), AGORA))
                .isInstanceOf(RegraNegocioException.class);
    }

    @Test
    void mediaIncremental() { // T22
        assertThat(politica.novaMedia(new BigDecimal("4.5"), 2, 3)).isEqualByComparingTo("4.0");
    }

    @Test
    void primeiraAvaliacaoViraAMedia() {
        assertThat(politica.novaMedia(BigDecimal.ZERO, 0, 4)).isEqualByComparingTo("4.0");
    }

    @Test
    void mediaArredondaParaUmaCasa() {
        assertThat(politica.novaMedia(new BigDecimal("4.7"), 3, 5)).isEqualByComparingTo("4.8"); // 4.775
    }

    private void entregar() {
        pedido.mudarStatus(StatusPedido.ENTREGUE, AtorStatus.RESTAURANTE, AGORA);
    }
}
