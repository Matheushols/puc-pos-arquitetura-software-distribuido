package br.pucminas.plantao.modelo.servicos;

import br.pucminas.plantao.modelo.entidades.Atendimento;
import br.pucminas.plantao.modelo.entidades.Cor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static br.pucminas.plantao.modelo.Exemplos.as;
import static br.pucminas.plantao.modelo.Exemplos.classificado;
import static org.assertj.core.api.Assertions.assertThat;

class OrdenadorFilaTest {

    private final OrdenadorFila ordenador = new OrdenadorFila();

    @Test
    @DisplayName("T05: P11 laranja desde 20:15 e P08 reclassificada às 20:20 ficam à frente dos verdes e do azul")
    void t05FilaAsVinteEVinte() {
        Atendimento p05 = classificado("P05", Cor.AZUL, "19:15");
        Atendimento p07 = classificado("P07", Cor.VERDE, "19:25");
        Atendimento p08 = classificado("P08", Cor.VERDE, "19:45");
        Atendimento p10 = classificado("P10", Cor.VERDE, "20:05");
        Atendimento p11 = classificado("P11", Cor.LARANJA, "20:15");
        p08.reclassificar(Cor.LARANJA, "dor no peito piorou", "Enf. Paula", as("20:20"));

        List<Atendimento> fila = ordenador.ordenar(List.of(p05, p07, p08, p10, p11));

        assertThat(fila).extracting(Atendimento::getSenha).containsExactly("P11", "P08", "P07", "P10", "P05");
    }

    @Test
    @DisplayName("T09: vermelho não aparece na fila")
    void t09VermelhoForaDaFila() {
        Atendimento vermelho = classificado("P12", Cor.VERMELHO, "19:40");
        Atendimento p07 = classificado("P07", Cor.VERDE, "19:25");

        assertThat(ordenador.ordenar(List.of(vermelho, p07))).extracting(Atendimento::getSenha)
                .containsExactly("P07");
    }

    @Test
    @DisplayName("T06: um amarelo que melhora para verde mantém a posição pela hora original")
    void t06MenosGraveMantemAPosicao() {
        Atendimento p06 = classificado("P06", Cor.AMARELO, "19:20");
        Atendimento p07 = classificado("P07", Cor.VERDE, "19:25");
        p06.reclassificar(Cor.VERDE, "melhorou após analgesia", "Enf. Paula", as("19:50"));

        assertThat(ordenador.ordenar(List.of(p07, p06))).extracting(Atendimento::getSenha)
                .containsExactly("P06", "P07");
    }
}
