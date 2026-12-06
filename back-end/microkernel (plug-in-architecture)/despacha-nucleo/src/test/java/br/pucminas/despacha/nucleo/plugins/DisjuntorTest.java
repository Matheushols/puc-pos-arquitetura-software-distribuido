package br.pucminas.despacha.nucleo.plugins;

import br.pucminas.despacha.nucleo.RelogioAjustavel;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class DisjuntorTest {

    private final RelogioAjustavel relogio = new RelogioAjustavel(Instant.parse("2026-12-06T14:30:00Z"));
    private final Disjuntor disjuntor = new Disjuntor(5, Duration.ofSeconds(60), relogio);

    @Test
    void abreDepoisDeCincoFalhasSeguidasEFicaAbertoPorSessentaSegundos() { // T19
        falhar(4);
        assertThat(disjuntor.permiteChamada()).isTrue();

        falhar(1);
        assertThat(disjuntor.permiteChamada()).isFalse();
        assertThat(disjuntor.estado()).isEqualTo(new EstadoDisjuntor(true, 5, Instant.parse("2026-12-06T14:31:00Z")));

        relogio.avancar(Duration.ofSeconds(59));
        assertThat(disjuntor.permiteChamada()).isFalse();
    }

    @Test
    void sucessoZeraAsFalhasSeguidas() {
        falhar(4);
        disjuntor.registrarSucesso();
        falhar(4);

        assertThat(disjuntor.permiteChamada()).isTrue();
    }

    @Test
    void depoisDoTempoUmaUnicaChamadaTestaSeOPluginVoltou() {
        falhar(5);
        relogio.avancar(Duration.ofSeconds(60));

        assertThat(disjuntor.permiteChamada()).isTrue();
        assertThat(disjuntor.permiteChamada()).isFalse();

        disjuntor.registrarSucesso();
        assertThat(disjuntor.permiteChamada()).isTrue();
        assertThat(disjuntor.estado().suspenso()).isFalse();
    }

    @Test
    void chamadaDeTesteQueFalhaSuspendeDeNovo() {
        falhar(5);
        relogio.avancar(Duration.ofSeconds(61));
        assertThat(disjuntor.permiteChamada()).isTrue();

        disjuntor.registrarFalha();

        assertThat(disjuntor.permiteChamada()).isFalse();
        assertThat(disjuntor.estado().suspensoAte()).isEqualTo(Instant.parse("2026-12-06T14:32:01Z"));
    }

    private void falhar(int vezes) {
        for (int i = 0; i < vezes; i++) {
            disjuntor.registrarFalha();
        }
    }
}
