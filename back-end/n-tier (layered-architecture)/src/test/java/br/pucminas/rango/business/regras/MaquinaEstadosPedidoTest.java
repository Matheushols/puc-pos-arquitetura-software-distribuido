package br.pucminas.rango.business.regras;

import br.pucminas.rango.business.excecao.RegraNegocioException;
import br.pucminas.rango.business.excecao.TransicaoInvalidaException;
import br.pucminas.rango.business.regras.MaquinaEstadosPedido.Transicao;
import br.pucminas.rango.model.AtorStatus;
import br.pucminas.rango.model.StatusPedido;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.EnumSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MaquinaEstadosPedidoTest {

    private final MaquinaEstadosPedido maquina = new MaquinaEstadosPedido();

    @ParameterizedTest(name = "{0} em {1} vai para {2} pelo ator {3}")
    @CsvSource({
            "CONFIRMAR,       CRIADO,            CONFIRMADO,        RESTAURANTE",
            "INICIAR_PREPARO, CONFIRMADO,        EM_PREPARO,        RESTAURANTE",
            "DESPACHAR,       EM_PREPARO,        SAIU_PARA_ENTREGA, RESTAURANTE",
            "ENTREGAR,        SAIU_PARA_ENTREGA, ENTREGUE,          RESTAURANTE",
            "CANCELAR,        CRIADO,            CANCELADO,         CLIENTE",
            "CANCELAR,        CONFIRMADO,        CANCELADO,         CLIENTE",
            "RECUSAR,         CRIADO,            CANCELADO,         RESTAURANTE",
            "EXPIRAR,         CRIADO,            CANCELADO,         SISTEMA"
    })
    void transicoesPermitidas(AcaoPedido acao, StatusPedido origem, StatusPedido destino, AtorStatus ator) {
        assertThat(maquina.validar(1L, origem, acao)).isEqualTo(new Transicao(destino, ator));
    }

    @Test
    void qualquerOutraCombinacaoERejeitada() {
        Set<String> permitidas = Set.of("CONFIRMAR/CRIADO", "INICIAR_PREPARO/CONFIRMADO", "DESPACHAR/EM_PREPARO",
                "ENTREGAR/SAIU_PARA_ENTREGA", "CANCELAR/CRIADO", "CANCELAR/CONFIRMADO", "RECUSAR/CRIADO", "EXPIRAR/CRIADO");

        for (AcaoPedido acao : AcaoPedido.values()) {
            for (StatusPedido status : EnumSet.allOf(StatusPedido.class)) {
                if (!permitidas.contains(acao + "/" + status)) {
                    assertThatThrownBy(() -> maquina.validar(1L, status, acao))
                            .as("%s em %s", acao, status)
                            .isInstanceOf(TransicaoInvalidaException.class);
                }
            }
        }
    }

    @Test
    void clienteNaoCancelaPedidoEmPreparo() { // T16
        assertThatThrownBy(() -> maquina.validar(42L, StatusPedido.EM_PREPARO, AcaoPedido.CANCELAR))
                .isInstanceOf(TransicaoInvalidaException.class)
                .hasMessage("Pedido 42 está em EM_PREPARO e não pode ser cancelado.");
    }

    @Test
    void restauranteNaoRecusaPedidoConfirmado() { // T17
        assertThatThrownBy(() -> maquina.validar(42L, StatusPedido.CONFIRMADO, AcaoPedido.RECUSAR))
                .isInstanceOf(TransicaoInvalidaException.class)
                .hasMessage("Pedido 42 está em CONFIRMADO e não pode ser recusado.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "    ", "nao"})
    void motivoCurtoDemaisERejeitado(String motivo) {
        assertThatThrownBy(() -> maquina.validarMotivo(motivo)).isInstanceOf(RegraNegocioException.class);
    }

    @Test
    void motivoAusenteOuLongoDemaisERejeitado() {
        assertThatThrownBy(() -> maquina.validarMotivo(null)).isInstanceOf(RegraNegocioException.class);
        assertThatThrownBy(() -> maquina.validarMotivo("x".repeat(201))).isInstanceOf(RegraNegocioException.class);
    }

    @Test
    void motivoDentroDosLimitesEAceito() {
        assertThatCode(() -> maquina.validarMotivo("Mudei de ideia")).doesNotThrowAnyException();
        assertThatCode(() -> maquina.validarMotivo("x".repeat(200))).doesNotThrowAnyException();
    }
}
