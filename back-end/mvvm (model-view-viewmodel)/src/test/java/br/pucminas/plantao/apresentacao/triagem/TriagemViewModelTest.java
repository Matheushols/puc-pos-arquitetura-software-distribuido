package br.pucminas.plantao.apresentacao.triagem;

import br.pucminas.plantao.RelogioFalso;
import br.pucminas.plantao.modelo.dados.DadosTriagem;
import br.pucminas.plantao.modelo.dados.ItemTriagem;
import br.pucminas.plantao.modelo.entidades.Cor;
import br.pucminas.plantao.modelo.eventos.BarramentoEventos;
import br.pucminas.plantao.modelo.eventos.EventoFila;
import br.pucminas.plantao.modelo.servicos.ConsultasDoPlantao;
import br.pucminas.plantao.modelo.servicos.ServicoAtendimento;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.UUID;

import static br.pucminas.plantao.modelo.Exemplos.as;
import static br.pucminas.plantao.modelo.Exemplos.item;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Section 17: the validation of the triage form, as properties. */
class TriagemViewModelTest {

    private final RelogioFalso relogio = new RelogioFalso(as("20:20"));
    private final BarramentoEventos barramento = new BarramentoEventos(Runnable::run);
    private final ConsultasDoPlantao consultas = mock(ConsultasDoPlantao.class);
    private final ServicoAtendimento servico = mock(ServicoAtendimento.class);
    private final UUID p01 = UUID.randomUUID();
    private final UUID p08 = UUID.randomUUID();
    private TriagemViewModel vm;

    @BeforeEach
    void abrirATriagem() {
        when(consultas.aguardandoTriagem()).thenReturn(List.of(new ItemTriagem(p01, "P01", "Ana S.", as("18:40"))));
        when(consultas.filaAtual()).thenReturn(List.of(item(p08, "P08", Cor.VERDE, as("19:45"))));
        vm = new TriagemViewModel(consultas, servico, barramento, relogio);
        vm.ativar();
    }

    @Test
    @DisplayName("Classificar: o comando só habilita com queixa e cor, e o formulário limpa depois")
    void classificar() {
        vm.selecionar(p01);
        assertThat(vm.modo().get()).isEqualTo(ModoTriagem.CLASSIFICAR);
        assertThat(vm.classificar().habilitado().get()).isFalse();

        vm.queixa().definir("febre e tosse");
        vm.corEscolhida().definir(Cor.AMARELO);
        vm.temperatura().definir(38.46);
        assertThat(vm.classificar().habilitado().get()).isTrue();
        vm.classificar().executar();

        ArgumentCaptor<DadosTriagem> dados = ArgumentCaptor.forClass(DadosTriagem.class);
        verify(servico).classificar(eq(p01), dados.capture());
        assertThat(dados.getValue().cor()).isEqualTo(Cor.AMARELO);
        assertThat(dados.getValue().sinais().temperatura()).hasToString("38.5");
        assertThat(vm.modo().get()).isEqualTo(ModoTriagem.NENHUM);
        assertThat(vm.queixa().get()).isEmpty();
    }

    @Test
    @DisplayName("Seção 17: campo obrigatório apagado mostra o erro e desabilita o botão")
    void campoObrigatorioVazio() {
        vm.selecionar(p01);
        vm.corEscolhida().definir(Cor.VERDE);
        vm.queixa().definir("dor");
        vm.queixa().definir(" ");

        assertThat(vm.erros().get()).containsEntry(TriagemViewModel.QUEIXA, "Informe a queixa principal");
        assertThat(vm.classificar().habilitado().get()).isFalse();
    }

    @Test
    @DisplayName("Seção 17: saturação de 120% é inválida")
    void sinalVitalImpossivel() {
        vm.selecionar(p01);
        vm.queixa().definir("falta de ar");
        vm.corEscolhida().definir(Cor.LARANJA);
        vm.saturacao().definir(120);

        assertThat(vm.erros().get()).containsEntry(TriagemViewModel.SATURACAO, "Valor inválido (de 50 a 100)");
        assertThat(vm.classificar().habilitado().get()).isFalse();
    }

    @Test
    @DisplayName("T08: reclassificação sem justificativa: comando desabilitado e erro na propriedade")
    void t08ReclassificacaoSemJustificativa() {
        vm.selecionar(p08);
        vm.corEscolhida().definir(Cor.LARANJA);

        assertThat(vm.modo().get()).isEqualTo(ModoTriagem.RECLASSIFICAR);
        assertThat(vm.exigeJustificativa().get()).isTrue();
        assertThat(vm.reclassificar().habilitado().get()).isFalse();
        assertThat(vm.erros().get()).containsKey(TriagemViewModel.JUSTIFICATIVA);
        vm.reclassificar().executar();
        verify(servico, never()).reclassificar(any(), any(), any());

        vm.justificativa().definir("dor no peito piorou");
        assertThat(vm.erros().get()).isEmpty();
        vm.reclassificar().executar();
        verify(servico).reclassificar(p08, Cor.LARANJA, "dor no peito piorou");
    }

    @Test
    @DisplayName("Outra tela classificou o paciente escolhido: a seleção é desfeita com aviso")
    void selecaoTratadaPorOutraTela() {
        vm.selecionar(p01);
        when(consultas.aguardandoTriagem()).thenReturn(List.of());

        barramento.publicar(new EventoFila.PacienteClassificado(p01));

        assertThat(vm.modo().get()).isEqualTo(ModoTriagem.NENHUM);
        assertThat(vm.aviso().get()).contains("P01");
    }

    @Test
    @DisplayName("O evento da própria classificação não vira aviso de que outra tela tratou o paciente")
    void eventoDaPropriaTelaNaoAvisa() {
        doAnswer(chamada -> {
            when(consultas.aguardandoTriagem()).thenReturn(List.of());
            barramento.publicar(new EventoFila.PacienteClassificado(p01));
            return null;
        }).when(servico).classificar(eq(p01), any());
        vm.selecionar(p01);
        vm.queixa().definir("febre");
        vm.corEscolhida().definir(Cor.AMARELO);

        vm.classificar().executar();

        assertThat(vm.aviso().get()).isNull();
        assertThat(vm.modo().get()).isEqualTo(ModoTriagem.NENHUM);
    }
}
