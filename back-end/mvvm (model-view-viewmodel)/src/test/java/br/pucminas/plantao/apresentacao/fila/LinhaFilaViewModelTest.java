package br.pucminas.plantao.apresentacao.fila;

import br.pucminas.plantao.RelogioFalso;
import br.pucminas.plantao.modelo.dados.ItemFila;
import br.pucminas.plantao.modelo.entidades.Cor;
import br.pucminas.plantao.modelo.dados.Situacao;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static br.pucminas.plantao.modelo.Exemplos.item;
import static org.assertj.core.api.Assertions.assertThat;

/** Section 19.3: the logic of the screen without the screen. No browser, no Vaadin, no database. */
class LinhaFilaViewModelTest {

    private final RelogioFalso relogio = new RelogioFalso(Instant.parse("2026-12-18T23:15:00Z"));   // 20:15 em BH

    @Test
    @DisplayName("Seção 19.3: a linha entra em atenção aos 80% do alvo")
    void linhaEntraEmAtencaoAos80PorCentoDoAlvo() {
        var linha = LinhaFilaViewModel.de(atendimentoLaranjaDesde(relogio.agora()));

        relogio.avancar(Duration.ofMinutes(8));
        linha.recalcular(relogio.agora());

        assertThat(linha.situacao().get()).isEqualTo(Situacao.ATENCAO);
        assertThat(linha.textoEspera().get()).isEqualTo("8 min / alvo 10 min");
    }

    @Test
    @DisplayName("T01: laranja há 7 min fica no prazo, com 70% do alvo")
    void t01() {
        var linha = laranjaHa(7);

        assertThat(linha.situacao().get()).isEqualTo(Situacao.NO_PRAZO);
        assertThat(linha.percentualDoAlvo().get()).isEqualTo(70);
    }

    @Test
    @DisplayName("T02: laranja há 8 min fica em atenção, com 80% do alvo")
    void t02() {
        var linha = laranjaHa(8);

        assertThat(linha.situacao().get()).isEqualTo(Situacao.ATENCAO);
        assertThat(linha.percentualDoAlvo().get()).isEqualTo(80);
    }

    @Test
    @DisplayName("T03: laranja há 11 min está fora do prazo")
    void t03() {
        var linha = laranjaHa(11);

        assertThat(linha.situacao().get()).isEqualTo(Situacao.FORA_DO_PRAZO);
        assertThat(linha.percentualDoAlvo().get()).isEqualTo(110);
    }

    @Test
    @DisplayName("T04: verde há 96 min fica em atenção (80% de 120)")
    void t04() {
        var linha = LinhaFilaViewModel.de(item("P07", Cor.VERDE, relogio.agora()));

        linha.recalcular(relogio.agora().plus(Duration.ofMinutes(96)));

        assertThat(linha.situacao().get()).isEqualTo(Situacao.ATENCAO);
        assertThat(linha.textoEspera().get()).isEqualTo("96 min / alvo 120 min");
    }

    @Test
    @DisplayName("T13: um tique sem mudança de minuto não avisa nenhum ouvinte")
    void t13TiqueSemMudancaDeMinuto() {
        var linha = laranjaHa(3);
        List<Object> avisos = new ArrayList<>();
        linha.minutosNaCor().observar(avisos::add);
        linha.textoEspera().observar(avisos::add);
        linha.situacao().observar(avisos::add);
        linha.percentualDoAlvo().observar(avisos::add);

        linha.recalcular(relogio.agora().plus(Duration.ofMinutes(3).plusSeconds(15)));
        linha.recalcular(relogio.agora().plus(Duration.ofMinutes(3).plusSeconds(45)));

        assertThat(avisos).isEmpty();

        linha.recalcular(relogio.agora().plus(Duration.ofMinutes(4)));
        assertThat(avisos).isNotEmpty();
    }

    private LinhaFilaViewModel laranjaHa(int minutos) {
        var linha = LinhaFilaViewModel.de(atendimentoLaranjaDesde(relogio.agora()));
        linha.recalcular(relogio.agora().plus(Duration.ofMinutes(minutos)));
        return linha;
    }

    private static ItemFila atendimentoLaranjaDesde(Instant entrada) {
        return item("P11", Cor.LARANJA, entrada);
    }
}
