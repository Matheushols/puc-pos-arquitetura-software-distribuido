package br.pucminas.plantao.apresentacao.fila;

import br.pucminas.plantao.RelogioFalso;
import br.pucminas.plantao.modelo.dados.ItemFila;
import br.pucminas.plantao.modelo.dados.Operador;
import br.pucminas.plantao.modelo.dados.SituacaoConsultorio;
import br.pucminas.plantao.modelo.entidades.Cor;
import br.pucminas.plantao.modelo.entidades.EstadoConsultorio;
import br.pucminas.plantao.modelo.entidades.Perfil;
import br.pucminas.plantao.modelo.entidades.RegrasDeChamada;
import br.pucminas.plantao.modelo.eventos.BarramentoEventos;
import br.pucminas.plantao.modelo.eventos.EventoFila;
import br.pucminas.plantao.modelo.excecoes.RegraNegocioException;
import br.pucminas.plantao.modelo.servicos.ConsultasDoPlantao;
import br.pucminas.plantao.modelo.servicos.PoliticaTempoAlvo;
import br.pucminas.plantao.modelo.servicos.ServicoAtendimento;
import br.pucminas.plantao.modelo.servicos.ServicoChamadas;
import br.pucminas.plantao.modelo.servicos.ServicoConsultorios;
import br.pucminas.plantao.modelo.dados.Situacao;
import br.pucminas.plantao.modelo.servicos.UsuarioAtual;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static br.pucminas.plantao.modelo.Exemplos.as;
import static br.pucminas.plantao.modelo.Exemplos.item;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Section 19.1: the ViewModel with a fake clock and a fake model. */
class PainelFilaViewModelTest {

    static final UUID C1 = UUID.randomUUID();
    static final UUID C2 = UUID.randomUUID();

    private final RelogioFalso relogio = new RelogioFalso(as("20:20"));
    private final BarramentoEventos barramento = new BarramentoEventos(Runnable::run);
    private final ConsultasDoPlantao consultas = mock(ConsultasDoPlantao.class);
    private final ServicoChamadas chamadas = mock(ServicoChamadas.class);
    private final UsuarioAtual usuarioAtual = mock(UsuarioAtual.class);

    @BeforeEach
    void filaAsVinteEVinte() {
        when(usuarioAtual.atual()).thenReturn(new Operador(UUID.randomUUID(), "Dra. Helena", Perfil.MEDICO));
        when(consultas.filaAtual()).thenReturn(List.of(
                item("P11", Cor.LARANJA, as("20:15")),
                item("P08", Cor.LARANJA, as("20:20")),
                item("P07", Cor.VERDE, as("19:25")),
                item("P10", Cor.VERDE, as("20:05")),
                item("P05", Cor.AZUL, as("19:15"))));
        when(consultas.consultorios()).thenReturn(List.of(
                new SituacaoConsultorio(C1, "Consultório 1", EstadoConsultorio.LIVRE, null),
                new SituacaoConsultorio(C2, "Consultório 2", EstadoConsultorio.DESLOCADO, null)));
    }

    @Test
    @DisplayName("Seção 16.2: a fila das 20:20 com os contadores")
    void filaDasVinteEVinte() {
        PainelFilaViewModel vm = ativo();

        assertThat(vm.fila().itens()).extracting(LinhaFilaViewModel::senha)
                .containsExactly("P11", "P08", "P07", "P10", "P05");
        assertThat(vm.totalAguardando().get()).isEqualTo(5);
        assertThat(vm.maiorEspera().get()).isEqualTo("P05 · 65 min");
        assertThat(vm.contagemPorCor().get()).containsEntry(Cor.LARANJA, 2).containsEntry(Cor.VERDE, 2);
        assertThat(vm.fila().itens().getFirst().textoEspera().get()).isEqualTo("5 min / alvo 10 min");
    }

    @Test
    @DisplayName("Seção 16.3: os tiques levam a P11 a atenção às 20:23 e para fora do prazo às 20:26")
    void tiquesDaSecao16() {
        PainelFilaViewModel vm = ativo();
        LinhaFilaViewModel p11 = vm.fila().itens().getFirst();

        relogio.tique(Duration.ofMinutes(3));
        assertThat(p11.situacao().get()).isEqualTo(Situacao.ATENCAO);
        relogio.tique(Duration.ofMinutes(3));
        assertThat(p11.situacao().get()).isEqualTo(Situacao.FORA_DO_PRAZO);
    }

    @Test
    @DisplayName("T10: com o C2 deslocado, o comando de chamar do C2 fica desabilitado")
    void t10ConsultorioDeslocado() {
        PainelFilaViewModel vm = ativo();

        assertThat(vm.chamarProximo(C1).habilitado().get()).isTrue();
        assertThat(vm.chamarProximo(C2).habilitado().get()).isFalse();
        assertThat(vm.consultorio(C2).textoEstado().get()).isEqualTo("Médico na emergência");
    }

    @Test
    @DisplayName("Seção 17: com a fila vazia, chamar fica desabilitado")
    void filaVaziaDesabilitaChamar() {
        when(consultas.filaAtual()).thenReturn(List.of());

        assertThat(ativo().chamarProximo(C1).habilitado().get()).isFalse();
    }

    @Test
    @DisplayName("O comando chama o modelo; uma recusa vira aviso, não erro")
    void comandoChamaOModelo() {
        PainelFilaViewModel vm = ativo();
        doThrow(new RegraNegocioException("Consultório 1 não está livre")).when(chamadas).chamarProximo(any());

        vm.chamarProximo(C1).executar();

        verify(chamadas).chamarProximo(C1);
        assertThat(vm.aviso().get()).isEqualTo("Consultório 1 não está livre");
    }

    @Test
    @DisplayName("T14: PacienteClassificado com 3 ViewModels abertos: os 3 atualizam a lista")
    void t14TresTelasAtualizam() {
        List<PainelFilaViewModel> telas = IntStream.range(0, 3).mapToObj(i -> ativo()).toList();
        ItemFila p04 = item("P04", Cor.LARANJA, as("20:20"));
        when(consultas.filaAtual()).thenReturn(List.of(p04));

        barramento.publicar(new EventoFila.PacienteClassificado(p04.atendimentoId()));

        assertThat(telas).allSatisfy(vm ->
                assertThat(vm.fila().itens()).extracting(LinhaFilaViewModel::senha).containsExactly("P04"));
    }

    @Test
    @DisplayName("T15: um ViewModel desativado (aba fechada) não recebe mais eventos nem tiques")
    void t15AbaFechada() {
        PainelFilaViewModel aberta = ativo();
        PainelFilaViewModel fechada = ativo();
        fechada.desativar();
        when(consultas.filaAtual()).thenReturn(List.of());

        barramento.publicar(new EventoFila.PacienteChamado(UUID.randomUUID(), C1, 1));

        assertThat(aberta.fila().itens()).isEmpty();
        assertThat(fechada.fila().itens()).hasSize(5);
        assertThat(barramento.quantidadeDeOuvintes()).isEqualTo(1);
        assertThat(relogio.quantidadeDeOuvintes()).isEqualTo(1);
    }

    @Test
    @DisplayName("Filtro por cor: a lista mostra só a cor escolhida")
    void filtroPorCor() {
        PainelFilaViewModel vm = ativo();

        vm.filtroCor().definir(Cor.VERDE);

        assertThat(vm.fila().itens()).extracting(LinhaFilaViewModel::senha).containsExactly("P07", "P10");
        assertThat(vm.totalAguardando().get()).isEqualTo(5);
    }

    @Test
    @DisplayName("A mesma linha sobrevive à recarga: a reclassificação muda a cor da linha existente")
    void linhaReaproveitada() {
        PainelFilaViewModel vm = ativo();
        LinhaFilaViewModel p07 = vm.fila().itens().get(2);
        when(consultas.filaAtual()).thenReturn(List.of(
                item(p07.atendimentoId(), "P07", Cor.LARANJA, as("20:20"))));

        barramento.publicar(new EventoFila.PacienteReclassificado(p07.atendimentoId()));

        assertThat(vm.fila().itens()).containsExactly(p07);
        assertThat(p07.cor().get()).isEqualTo(Cor.LARANJA);
    }

    private PainelFilaViewModel ativo() {
        PainelFilaViewModel vm = new PainelFilaViewModel(consultas, chamadas, mock(ServicoConsultorios.class),
                mock(ServicoAtendimento.class), usuarioAtual, PoliticaTempoAlvo.PADRAO, RegrasDeChamada.PADRAO,
                barramento, relogio);
        vm.ativar();
        return vm;
    }
}
