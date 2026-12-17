package br.pucminas.rotaviva.monitoramento.regras;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import br.pucminas.rotaviva.monitoramento.regras.AvaliadorDesvio.Acao;

/** RN05 and RN06 (T06 to T08). */
class AvaliadorDesvioTest {

    private final AvaliadorDesvio avaliador = new AvaliadorDesvio(3);

    @Test
    void duasForaEDepoisDentroNaoAlerta() {
        // T06
        var primeira = avaliador.avaliar(EstadoDesvio.DENTRO, 1_240, 1_000);
        var segunda = avaliador.avaliar(primeira.estado(), 1_810, 1_000);
        var volta = avaliador.avaliar(segunda.estado(), 400, 1_000);

        assertThat(primeira.acao()).isEqualTo(Acao.NENHUMA);
        assertThat(segunda.acao()).isEqualTo(Acao.NENHUMA);
        assertThat(volta.acao()).isEqualTo(Acao.NENHUMA);
        assertThat(volta.estado()).isEqualTo(EstadoDesvio.DENTRO);
    }

    @Test
    void terceiraSeguidaForaAlertaUmaVezSo() {
        // T07, with the distances of section 16.5
        var as10h05 = avaliador.avaliar(EstadoDesvio.DENTRO, 620, 1_000);
        var as10h05m10 = avaliador.avaliar(as10h05.estado(), 1_240, 1_000);
        var as10h05m20 = avaliador.avaliar(as10h05m10.estado(), 1_810, 1_000);
        var as10h05m30 = avaliador.avaliar(as10h05m20.estado(), 2_390, 1_000);
        var as10h05m40 = avaliador.avaliar(as10h05m30.estado(), 2_900, 1_000);

        assertThat(as10h05m10.estado().foraSeguidas()).isEqualTo(1);
        assertThat(as10h05m20.estado().foraSeguidas()).isEqualTo(2);
        assertThat(as10h05m30.acao()).isEqualTo(Acao.ALERTAR);
        assertThat(as10h05m40.acao()).isEqualTo(Acao.NENHUMA);
    }

    @Test
    void exatamenteMilMetrosEDentro() {
        // T08
        var noLimite = avaliador.avaliar(new EstadoDesvio(2, false), 1_000.0, 1_000);

        assertThat(noLimite.estado()).isEqualTo(EstadoDesvio.DENTRO);
        assertThat(avaliador.avaliar(new EstadoDesvio(2, false), 1_000.4, 1_000).acao()).isEqualTo(Acao.NENHUMA);
        assertThat(avaliador.avaliar(new EstadoDesvio(2, false), 1_000.6, 1_000).acao()).isEqualTo(Acao.ALERTAR);
    }

    @Test
    void voltarAoCorredorResolveODesvio() {
        var volta = avaliador.avaliar(new EstadoDesvio(40, true), 300, 1_000);

        assertThat(volta.acao()).isEqualTo(Acao.RESOLVER);
    }
}
