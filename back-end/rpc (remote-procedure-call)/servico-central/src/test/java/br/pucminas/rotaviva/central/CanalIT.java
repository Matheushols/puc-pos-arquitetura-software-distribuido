package br.pucminas.rotaviva.central;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;

import br.pucminas.rotaviva.central.v1.Confirmacao;
import br.pucminas.rotaviva.central.v1.EventoConversa;
import br.pucminas.rotaviva.central.v1.FiltroConversas;
import br.pucminas.rotaviva.central.v1.InicioPausa;
import br.pucminas.rotaviva.central.v1.MensagemCentral;
import br.pucminas.rotaviva.central.v1.MensagemMotorista;
import br.pucminas.rotaviva.central.v1.NovoTexto;
import br.pucminas.rotaviva.central.v1.Ordem;
import br.pucminas.rotaviva.central.v1.StatusOrdem;
import br.pucminas.rotaviva.central.v1.TextoLivre;
import br.pucminas.rotaviva.monitoramento.v1.Alerta;
import br.pucminas.rotaviva.monitoramento.v1.TipoAlerta;
import br.pucminas.rotaviva.plataforma.teste.Cabecalhos;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;

/** RF09 and RF10: the bidirectional channel, with the 11:25-11:38 exchange of section 16.6. */
class CanalIT extends TesteDaCentral {

    @Test
    void trocaDoExemploEntreOnzeEVinteECincoEOnzeETrintaEOito() {
        ColetorDeFluxo<EventoConversa> painel = new ColetorDeFluxo<>();
        centralAssincrona(PAULA).acompanharConversas(FiltroConversas.newBuilder().setMotoristaId(SERGIO).build(),
                painel);
        App app = abrirApp();
        Awaitility.await().atMost(5, TimeUnit.SECONDS).until(MONITORAMENTO::assinado);

        // 11:25: Monitoramento raises the driving-time warning and Central forwards it to the app.
        MONITORAMENTO.empurrar(Alerta.newBuilder().setVeiculoId(CAMINHAO).setTipo(TipoAlerta.AVISO_JORNADA)
                .setRestanteJornadaS(900).build());
        assertThat(app.recebidas().esperar(1).getFirst().getAvisoJornada().getRestanteS()).isEqualTo(900);

        // 11:26: Paula sends the order; it goes out at once (tentativa 1).
        RELOGIO.definir(Instant.parse("2027-03-15T11:26:00-03:00"));
        Ordem enviada = ordem("Pare no posto do km 112 para a pausa");
        assertThat(enviada.getStatus()).isEqualTo(StatusOrdem.ENTREGUE);
        Ordem recebida = app.ordens(1).getFirst();
        assertThat(recebida.getTentativa()).isEqualTo(1);
        assertThat(recebida.getInstrucao()).isEqualTo("Pare no posto do km 112 para a pausa");

        // 11:27: Sergio confirms; 11:38: he starts the pause.
        app.enviar(MensagemMotorista.newBuilder()
                .setConfirmacao(Confirmacao.newBuilder().setOrdemId(recebida.getId())).build());
        Instant inicioDaPausa = Instant.parse("2027-03-15T11:38:00-03:00");
        app.enviar(MensagemMotorista.newBuilder()
                .setInicioPausa(InicioPausa.newBuilder().setInstanteMs(inicioDaPausa.toEpochMilli())).build());

        assertThat(painel.esperar(2)).extracting(evento -> evento.getMensagem().getConteudoCase())
                .containsExactly(MensagemMotorista.ConteudoCase.CONFIRMACAO, MensagemMotorista.ConteudoCase.INICIO_PAUSA);
        assertThat(painel.recebidas.getFirst().getVeiculoId()).isEqualTo(CAMINHAO);
        assertThat(statusNoBanco(recebida.getId())).isEqualTo("CONFIRMADA");
        assertThat(jdbc.sql("SELECT count(*) FROM pausa_informada WHERE motorista_id = 42 AND fim IS NULL")
                .query(Long.class).single()).isEqualTo(1);
        app.fechar();
    }

    @Test
    void avisoDeOutroVeiculoNaoChegaAoApp() {
        App app = abrirApp();
        Awaitility.await().atMost(5, TimeUnit.SECONDS).until(MONITORAMENTO::assinado);

        MONITORAMENTO.empurrar(Alerta.newBuilder().setVeiculoId(1001).setTipo(TipoAlerta.AVISO_JORNADA)
                .setRestanteJornadaS(900).build());
        MONITORAMENTO.empurrar(Alerta.newBuilder().setVeiculoId(CAMINHAO).setTipo(TipoAlerta.DESVIO_DE_ROTA).build());
        MONITORAMENTO.empurrar(Alerta.newBuilder().setVeiculoId(CAMINHAO).setTipo(TipoAlerta.LIMITE_JORNADA).build());

        assertThat(app.recebidas().esperar(1)).extracting(MensagemCentral::getConteudoCase)
                .containsExactly(MensagemCentral.ConteudoCase.AVISO_JORNADA);
        assertThat(app.recebidas().recebidas.getFirst().getAvisoJornada().getRestanteS()).isZero();
        app.fechar();
    }

    @Test
    void textoDaCentralChegaAoAppEOdoMotoristaAoPainel() {
        ColetorDeFluxo<EventoConversa> painel = new ColetorDeFluxo<>();
        centralAssincrona(PAULA).acompanharConversas(FiltroConversas.getDefaultInstance(), painel);
        App app = abrirApp();

        central(PAULA).enviarTexto(NovoTexto.newBuilder().setMotoristaId(SERGIO)
                .setTexto("Sergio, o que houve? Voce saiu da rota").build());
        app.enviar(MensagemMotorista.newBuilder().setTexto(TextoLivre.newBuilder()
                .setTexto("Desvio por acidente na pista, volto em 8 km")).build());

        assertThat(app.recebidas().esperar(1).getFirst().getTexto().getTexto()).contains("saiu da rota");
        assertThat(painel.esperar(1).getFirst().getMensagem().getTexto().getTexto()).contains("acidente");
        app.fechar();
    }

    @Test
    void textoParaMotoristaSemSinal() {
        assertThatThrownBy(() -> central(PAULA).enviarTexto(NovoTexto.newBuilder().setMotoristaId(SERGIO)
                .setTexto("Esta ai?").build()))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.FAILED_PRECONDITION));
    }

    @Test
    void primeiraMensagemIdentificaOVeiculo() {
        ColetorDeFluxo<MensagemCentral> recebidas = new ColetorDeFluxo<>();

        centralAssincrona(APP_DO_SERGIO).canal(recebidas).onNext(MensagemMotorista.newBuilder()
                .setConfirmacao(Confirmacao.newBuilder().setOrdemId("qualquer")).build());

        assertThat(recebidas.erro()).isInstanceOfSatisfying(StatusRuntimeException.class,
                erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT));
    }

    @Test
    void soOAppDoMotoristaAbreOCanal() {
        ColetorDeFluxo<MensagemCentral> doPainel = new ColetorDeFluxo<>();
        ColetorDeFluxo<MensagemCentral> semToken = new ColetorDeFluxo<>();

        centralAssincrona(PAULA).canal(doPainel);
        centralAssincrona(Cabecalhos.daBorda("app-motorista")).canal(semToken);

        assertThat(doPainel.erro()).isInstanceOfSatisfying(StatusRuntimeException.class,
                erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.PERMISSION_DENIED));
        assertThat(semToken.erro()).isInstanceOfSatisfying(StatusRuntimeException.class,
                erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.UNAUTHENTICATED));
    }

    @Test
    void outroMotoristaNaoConfirmaOrdemDoSergio() {
        App app = abrirApp();
        Ordem ordem = ordem("Retorne a rota");
        app.ordens(1);
        App doOutro = abrirAppDe("token-motorista-7");

        doOutro.enviar(MensagemMotorista.newBuilder()
                .setConfirmacao(Confirmacao.newBuilder().setOrdemId(ordem.getId())).build());

        Awaitility.await().during(300, TimeUnit.MILLISECONDS).atMost(2, TimeUnit.SECONDS)
                .until(() -> statusNoBanco(ordem.getId()).equals("ENTREGUE"));
        doOutro.fechar();
        app.fechar();
    }

    @Test
    void novoCanalDoMesmoMotoristaSubstituiOAnterior() {
        App antigo = abrirApp();
        App novo = abrirAppDe("token-sergio");

        Awaitility.await().atMost(5, TimeUnit.SECONDS).until(antigo.recebidas().fim::isDone);
        ordem("Retorne a base");
        assertThat(novo.ordens(1)).hasSize(1);
        assertThat(antigo.recebidas().recebidas).isEmpty();
        novo.fechar();
    }

    private App abrirAppDe(String token) {
        ColetorDeFluxo<MensagemCentral> recebidas = new ColetorDeFluxo<>();
        var envio = centralAssincrona(Cabecalhos.daBorda("app-motorista").token(token)).canal(recebidas);
        envio.onNext(MensagemMotorista.newBuilder()
                .setIdentificacao(br.pucminas.rotaviva.central.v1.Identificacao.newBuilder().setVeiculoId(CAMINHAO))
                .build());
        Awaitility.await().pollDelay(200, TimeUnit.MILLISECONDS).atMost(5, TimeUnit.SECONDS).until(() -> true);
        return new App(envio, recebidas);
    }
}
