package br.pucminas.rotaviva.ingestao;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import br.pucminas.rotaviva.plataforma.teste.Cabecalhos;
import br.pucminas.rotaviva.telemetria.v1.PedidoAcompanhamento;
import br.pucminas.rotaviva.telemetria.v1.PedidoFrota;
import br.pucminas.rotaviva.telemetria.v1.Posicao;
import io.grpc.Context;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;

/** AcompanharFrota and AcompanharVeiculo, server streaming (RF03, RF04, section 8.2). */
class FluxosIT extends TesteDaIngestao {

    @Test
    void frotaRetomaDoUltimoRecebidoSemPerderPosicoes() throws Exception {
        // T17: Monitoramento was down; it reopens with desde_ms = reception time of the last position it saw.
        Posicao primeira = posicao(CAMINHAO, SAIDA_DE_CONTAGEM);
        Posicao segunda = posicao(CAMINHAO, SAIDA_DE_CONTAGEM.plusSeconds(10));
        Posicao terceira = posicao(1001, SAIDA_DE_CONTAGEM.plusSeconds(10));
        enviarComoRastreador(CAMINHAO, List.of(primeira));
        RELOGIO.avancar(java.time.Duration.ofSeconds(10));
        long ultimaVista = RELOGIO.millis();
        enviarComoRastreador(CAMINHAO, List.of(segunda));
        RELOGIO.avancar(java.time.Duration.ofSeconds(10));
        enviarComoRastreador(1001, List.of(terceira));

        ColetorDeFluxo<Posicao> monitoramento = new ColetorDeFluxo<>();
        Context.CancellableContext chamada = Context.current().withCancellation();
        chamada.run(() -> telemetria(Cabecalhos.nenhum())
                .acompanharFrota(PedidoFrota.newBuilder().setDesdeMs(ultimaVista).build(), monitoramento));
        assertThat(monitoramento.esperar(2)).extracting(Posicao::getInstanteMs, Posicao::getVeiculoId)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(segunda.getInstanteMs(), CAMINHAO),
                        org.assertj.core.groups.Tuple.tuple(terceira.getInstanteMs(), 1001));
        assertThat(monitoramento.recebidas.get(0).getRecebidaMs()).isEqualTo(ultimaVista);

        Posicao aoVivo = posicao(CAMINHAO, SAIDA_DE_CONTAGEM.plusSeconds(20));
        enviarComoRastreador(CAMINHAO, List.of(aoVivo));

        assertThat(monitoramento.esperar(3)).last().extracting(Posicao::getInstanteMs)
                .isEqualTo(aoVivo.getInstanteMs());
        chamada.cancel(null);
    }

    @Test
    void frotaSemDesdeEntregaSoOQueChegaDepois() throws Exception {
        enviarComoRastreador(CAMINHAO, List.of(posicao(CAMINHAO, SAIDA_DE_CONTAGEM)));
        ColetorDeFluxo<Posicao> monitoramento = new ColetorDeFluxo<>();
        Context.CancellableContext chamada = Context.current().withCancellation();
        chamada.run(() -> telemetria(Cabecalhos.nenhum()).acompanharFrota(PedidoFrota.getDefaultInstance(),
                monitoramento));

        enviarComoRastreador(CAMINHAO, List.of(posicao(CAMINHAO, SAIDA_DE_CONTAGEM.plusSeconds(10))));

        assertThat(monitoramento.esperar(1)).hasSize(1);
        chamada.cancel(null);
    }

    @Test
    void frotaNaoEAbertaPelaBorda() {
        // T21 at the service: even if Envoy forwarded it, a call with x-forwarded-client-cert is not internal.
        ColetorDeFluxo<Posicao> deFora = new ColetorDeFluxo<>();

        telemetria(Cabecalhos.daBorda("veiculo-1042")).acompanharFrota(PedidoFrota.getDefaultInstance(), deFora);

        assertThat(deFora.erro()).isInstanceOfSatisfying(StatusRuntimeException.class,
                erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.PERMISSION_DENIED));
    }

    @Test
    void painelAcompanhaUmVeiculoComAUltimaPosicaoEAsNovas() throws Exception {
        Posicao ultimaConhecida = posicao(CAMINHAO, SAIDA_DE_CONTAGEM);
        enviarComoRastreador(CAMINHAO, List.of(ultimaConhecida));
        ColetorDeFluxo<Posicao> painel = new ColetorDeFluxo<>();
        Context.CancellableContext chamada = Context.current().withCancellation();
        chamada.run(() -> telemetria(Cabecalhos.daBorda("painel-central").token("token-paula"))
                .acompanharVeiculo(PedidoAcompanhamento.newBuilder().setVeiculoId(CAMINHAO).build(), painel));
        painel.esperar(1);

        enviarComoRastreador(1001, List.of(posicao(1001, SAIDA_DE_CONTAGEM.plusSeconds(10))));
        Posicao nova = posicao(CAMINHAO, SAIDA_DE_CONTAGEM.plusSeconds(10));
        enviarComoRastreador(CAMINHAO, List.of(nova));

        assertThat(painel.esperar(2)).extracting(Posicao::getInstanteMs)
                .containsExactly(ultimaConhecida.getInstanteMs(), nova.getInstanteMs());
        chamada.cancel(null);
    }

    @Test
    void motoristaNaoAcompanhaVeiculos() {
        ColetorDeFluxo<Posicao> app = new ColetorDeFluxo<>();

        telemetria(Cabecalhos.daBorda("app-motorista").token("token-sergio"))
                .acompanharVeiculo(PedidoAcompanhamento.newBuilder().setVeiculoId(CAMINHAO).build(), app);

        assertThat(app.erro()).isInstanceOfSatisfying(StatusRuntimeException.class,
                erro -> assertThat(erro.getStatus().getCode()).isEqualTo(Status.Code.PERMISSION_DENIED));
    }

    @Test
    void assinanteSaiDaListaQuandoCancela(@org.springframework.beans.factory.annotation.Autowired
            br.pucminas.rotaviva.ingestao.fluxo.DistribuidorPosicoes distribuidor) {
        int antes = distribuidor.assinantes();
        Context.CancellableContext chamada = Context.current().withCancellation();
        chamada.run(() -> telemetria(Cabecalhos.nenhum()).acompanharFrota(PedidoFrota.getDefaultInstance(),
                new ColetorDeFluxo<>()));
        org.awaitility.Awaitility.await().until(() -> distribuidor.assinantes() == antes + 1);

        chamada.cancel(null);

        org.awaitility.Awaitility.await().until(() -> distribuidor.assinantes() == antes);
    }
}
