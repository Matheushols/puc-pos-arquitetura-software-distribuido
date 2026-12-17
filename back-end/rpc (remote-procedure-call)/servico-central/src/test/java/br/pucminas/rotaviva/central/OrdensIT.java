package br.pucminas.rotaviva.central;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import br.pucminas.rotaviva.central.v1.Confirmacao;
import br.pucminas.rotaviva.central.v1.MensagemMotorista;
import br.pucminas.rotaviva.central.v1.NovaOrdem;
import br.pucminas.rotaviva.central.v1.Ordem;
import br.pucminas.rotaviva.central.v1.StatusOrdem;
import br.pucminas.rotaviva.central.v1.TipoOrdem;
import br.pucminas.rotaviva.monitoramento.v1.TipoAlerta;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;

/** RN11 and RN12: confirmation, resend after 5 minutes, escalation after 3 sends, delivery on reconnection. */
class OrdensIT extends TesteDaCentral {

    private static final Duration CINCO_MINUTOS = Duration.ofMinutes(5);

    @Test
    void ordemSemConfirmacaoEmCincoMinutosEReenviada() {
        // T14
        App app = abrirApp();
        Ordem ordem = ordem("Pare no posto do km 112 para a pausa");
        app.ordens(1);

        RELOGIO.avancar(CINCO_MINUTOS.minusSeconds(1));
        entrega.verificarSemConfirmacao();
        RELOGIO.avancar(Duration.ofSeconds(1));
        entrega.verificarSemConfirmacao();

        assertThat(app.ordens(2)).extracting(Ordem::getTentativa).containsExactly(1, 2);
        assertThat(app.ordens(2).get(1).getId()).isEqualTo(ordem.getId());
        app.fechar();
    }

    @Test
    void tresEnviosSemRespostaEscalamParaOOperador() {
        // T15
        App app = abrirApp();
        Ordem ordem = ordem("Pare no posto do km 112 para a pausa");
        for (int envio = 1; envio <= 3; envio++) {
            app.ordens(envio);
            RELOGIO.avancar(CINCO_MINUTOS);
            entrega.verificarSemConfirmacao();
        }

        assertThat(statusNoBanco(ordem.getId())).isEqualTo("ESCALADA");
        assertThat(app.recebidas().recebidas).hasSize(3);
        assertThat(MONITORAMENTO.registrados).singleElement().satisfies(alerta -> {
            assertThat(alerta.getTipo()).isEqualTo(TipoAlerta.ORDEM_SEM_CONFIRMACAO);
            assertThat(alerta.getVeiculoId()).isEqualTo(CAMINHAO);
            assertThat(alerta.getDescricao()).contains(ordem.getId(), "3 envios");
        });

        RELOGIO.avancar(CINCO_MINUTOS);
        entrega.verificarSemConfirmacao();
        assertThat(MONITORAMENTO.registrados).hasSize(1);
        app.fechar();
    }

    @Test
    void ordensComOAppDesconectadoChegamEmOrdemNaReconexao() {
        // T16
        Ordem primeira = ordem("Retorne a rota pela BR-262");
        RELOGIO.avancar(Duration.ofSeconds(30));
        Ordem segunda = ordem("Pare no posto do km 112 para a pausa");
        assertThat(primeira.getStatus()).isEqualTo(StatusOrdem.PENDENTE);
        assertThat(primeira.getTentativa()).isZero();

        App app = abrirApp();

        assertThat(app.ordens(2)).extracting(Ordem::getId).containsExactly(primeira.getId(), segunda.getId());
        assertThat(app.ordens(2)).extracting(Ordem::getTentativa).containsExactly(1, 1);
        app.fechar();
    }

    @Test
    void appSemSinalNaHoraDoReenvioRecebeNaReconexao() {
        App app = abrirApp();
        Ordem ordem = ordem("Retorne a rota");
        app.ordens(1);
        app.fechar();
        org.awaitility.Awaitility.await().until(() -> sessoes.doMotorista(SERGIO).isEmpty());

        RELOGIO.avancar(CINCO_MINUTOS);
        entrega.verificarSemConfirmacao();
        assertThat(statusNoBanco(ordem.getId())).isEqualTo("PENDENTE");

        App reconectado = abrirApp();
        assertThat(reconectado.ordens(1).getFirst().getTentativa()).isEqualTo(2);
        reconectado.fechar();
    }

    @Test
    void ordemConfirmadaNaoEReenviada() {
        App app = abrirApp();
        Ordem ordem = ordem("Retorne a base");
        app.ordens(1);
        app.enviar(MensagemMotorista.newBuilder()
                .setConfirmacao(Confirmacao.newBuilder().setOrdemId(ordem.getId())).build());
        org.awaitility.Awaitility.await().until(() -> statusNoBanco(ordem.getId()).equals("CONFIRMADA"));

        RELOGIO.avancar(CINCO_MINUTOS.multipliedBy(3));
        entrega.verificarSemConfirmacao();

        assertThat(app.recebidas().recebidas).hasSize(1);
        assertThat(MONITORAMENTO.registrados).isEmpty();
        app.fechar();
    }

    @Test
    void ordemSemInstrucao() {
        assertThatThrownBy(() -> central(PAULA).enviarOrdem(NovaOrdem.newBuilder().setMotoristaId(SERGIO)
                .setTipo(TipoOrdem.RETORNAR_A_BASE).setInstrucao(" ").build()))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT));
    }

    @Test
    void motoristaNaoEnviaOrdens() {
        assertThatThrownBy(() -> central(APP_DO_SERGIO).enviarOrdem(NovaOrdem.newBuilder().setMotoristaId(SERGIO)
                .setTipo(TipoOrdem.RETORNAR_A_BASE).setInstrucao("Volte").build()))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.PERMISSION_DENIED));
    }
}
