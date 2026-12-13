package br.pucminas.plantao.apresentacao.tv;

import br.pucminas.plantao.RelogioFalso;
import br.pucminas.plantao.modelo.dados.ChamadaRecente;
import br.pucminas.plantao.modelo.entidades.Cor;
import br.pucminas.plantao.modelo.eventos.BarramentoEventos;
import br.pucminas.plantao.modelo.eventos.EventoFila;
import br.pucminas.plantao.modelo.servicos.ConsultasDoPlantao;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static br.pucminas.plantao.modelo.Exemplos.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TvSalaEsperaViewModelTest {

    private final RelogioFalso relogio = new RelogioFalso(as("20:37"));
    private final BarramentoEventos barramento = new BarramentoEventos(Runnable::run);
    private final ConsultasDoPlantao consultas = mock(ConsultasDoPlantao.class);

    @Test
    @DisplayName("Seção 16.6: senha e consultório atuais, e as últimas chamadas")
    void telaDaSecao16() {
        when(consultas.ultimasChamadas()).thenReturn(List.of(
                chamada("P11", "20:37"), chamada("P09", "20:12"), chamada("P03", "19:52"), chamada("P06", "19:27")));
        TvSalaEsperaViewModel vm = new TvSalaEsperaViewModel(consultas, barramento, relogio);

        vm.ativar();

        assertThat(vm.senhaAtual().get()).isEqualTo("P11");
        assertThat(vm.consultorioAtual().get()).isEqualTo("1");
        assertThat(vm.ultimasChamadas().itens()).containsExactly("P09 – 1", "P03 – 1", "P06 – 1");
        assertThat(vm.tocarAviso().get()).isFalse();
    }

    @Test
    @DisplayName("RF09: uma chamada nova atualiza a TV e pede o aviso sonoro")
    void chamadaNovaTocaOAviso() {
        when(consultas.ultimasChamadas()).thenReturn(List.of());
        TvSalaEsperaViewModel vm = new TvSalaEsperaViewModel(consultas, barramento, relogio);
        vm.ativar();
        when(consultas.ultimasChamadas()).thenReturn(List.of(chamada("P11", "20:37")));

        barramento.publicar(new EventoFila.PacienteChamado(UUID.randomUUID(), UUID.randomUUID(), 1));

        assertThat(vm.senhaAtual().get()).isEqualTo("P11");
        assertThat(vm.tocarAviso().get()).isTrue();
        vm.avisoTocado();
        assertThat(vm.tocarAviso().get()).isFalse();
    }

    @Test
    @DisplayName("T18: a TvSalaEsperaViewModel não tem nenhuma propriedade com nome, iniciais, cor ou queixa")
    void t18SemDadosPessoais() {
        List<String> proibidos = List.of("nome", "inicia", "cor", "queixa", "paciente", "cpf");
        Field[] campos = TvSalaEsperaViewModel.class.getDeclaredFields();
        Method[] metodos = TvSalaEsperaViewModel.class.getDeclaredMethods();

        assertThat(Arrays.stream(campos).map(Field::getName))
                .noneMatch(nome -> proibidos.stream().anyMatch(nome.toLowerCase()::contains));
        assertThat(Arrays.stream(metodos).map(Method::getName))
                .noneMatch(nome -> proibidos.stream().anyMatch(nome.toLowerCase()::contains));
        assertThat(Arrays.stream(campos).map(Field::getGenericType))
                .noneMatch(TvSalaEsperaViewModelTest::envolveCor);
        assertThat(Arrays.stream(ChamadaRecente.class.getRecordComponents()).map(c -> c.getName()))
                .containsExactly("senha", "consultorio", "em");
    }

    private static boolean envolveCor(Type tipo) {
        if (tipo == Cor.class) {
            return true;
        }
        return tipo instanceof ParameterizedType parametrizado
                && Arrays.stream(parametrizado.getActualTypeArguments()).anyMatch(TvSalaEsperaViewModelTest::envolveCor);
    }

    private static ChamadaRecente chamada(String senha, String hora) {
        return new ChamadaRecente(senha, "Consultório 1", as(hora));
    }
}
