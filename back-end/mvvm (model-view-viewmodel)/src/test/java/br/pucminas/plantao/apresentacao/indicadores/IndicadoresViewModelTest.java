package br.pucminas.plantao.apresentacao.indicadores;

import br.pucminas.plantao.RelogioFalso;
import br.pucminas.plantao.modelo.eventos.BarramentoEventos;
import br.pucminas.plantao.modelo.servicos.CalculadoraIndicadores;
import br.pucminas.plantao.modelo.servicos.CalculadoraIndicadoresTestAccess;
import br.pucminas.plantao.modelo.servicos.ConsultasDoPlantao;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static br.pucminas.plantao.modelo.Exemplos.SEXTA;
import static br.pucminas.plantao.modelo.Exemplos.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class IndicadoresViewModelTest {

    @Test
    @DisplayName("Seção 16.5: a tabela formatada como o coordenador a lê")
    void tabelaDaSecao16() {
        ConsultasDoPlantao consultas = mock(ConsultasDoPlantao.class);
        when(consultas.indicadores(SEXTA)).thenReturn(new CalculadoraIndicadores()
                .calcular(SEXTA, CalculadoraIndicadoresTestAccess.noiteDeSexta()));
        IndicadoresViewModel vm = new IndicadoresViewModel(consultas, new BarramentoEventos(Runnable::run),
                new RelogioFalso(as("22:00")));

        vm.ativar();

        assertThat(vm.porCor().itens()).extracting(LinhaIndicador::rotulo, LinhaIndicador::atendidos,
                        LinhaIndicador::esperaMedia, LinhaIndicador::noPrazo)
                .containsExactly(
                        tuple("Laranja", 3, "≈ 31 min", "0 de 3 (0%)"),
                        tuple("Amarelo", 3, "8 min", "3 de 3 (100%)"),
                        tuple("Verde", 4, "≈ 53 min", "4 de 4 (100%)"),
                        tuple("Azul", 1, "132 min", "1 de 1 (100%)"));
        assertThat(vm.percentualNoPrazo().get()).isEqualTo("8 de 11 (72,7%)");
        assertThat(vm.maiorEspera().get()).isEqualTo("132 min (P05)");
    }
}
