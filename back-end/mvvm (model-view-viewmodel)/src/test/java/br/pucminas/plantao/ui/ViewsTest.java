package br.pucminas.plantao.ui;

import br.pucminas.plantao.RelogioFalso;
import br.pucminas.plantao.apresentacao.fila.LinhaFilaViewModel;
import br.pucminas.plantao.apresentacao.fila.PainelFilaViewModel;
import br.pucminas.plantao.apresentacao.triagem.TriagemViewModel;
import br.pucminas.plantao.apresentacao.tv.TvSalaEsperaViewModel;
import br.pucminas.plantao.modelo.dados.ChamadaRecente;
import br.pucminas.plantao.modelo.dados.ItemTriagem;
import br.pucminas.plantao.modelo.dados.Operador;
import br.pucminas.plantao.modelo.dados.SituacaoConsultorio;
import br.pucminas.plantao.modelo.entidades.Cor;
import br.pucminas.plantao.modelo.entidades.EstadoConsultorio;
import br.pucminas.plantao.modelo.entidades.Perfil;
import br.pucminas.plantao.modelo.entidades.RegrasDeChamada;
import br.pucminas.plantao.modelo.eventos.BarramentoEventos;
import br.pucminas.plantao.modelo.eventos.EventoFila;
import br.pucminas.plantao.modelo.servicos.ConsultasDoPlantao;
import br.pucminas.plantao.modelo.servicos.PoliticaTempoAlvo;
import br.pucminas.plantao.modelo.servicos.ServicoAtendimento;
import br.pucminas.plantao.modelo.servicos.ServicoChamadas;
import br.pucminas.plantao.modelo.servicos.ServicoConsultorios;
import br.pucminas.plantao.modelo.servicos.UsuarioAtual;
import br.pucminas.plantao.ui.views.PainelFilaView;
import br.pucminas.plantao.ui.views.TriagemView;
import br.pucminas.plantao.ui.views.TvSalaEsperaView;
import com.github.mvysny.kaributesting.v10.ButtonKt;
import com.github.mvysny.kaributesting.v10.HasValueUtilsKt;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.data.provider.DataChangeEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static br.pucminas.plantao.modelo.Exemplos.as;
import static br.pucminas.plantao.modelo.Exemplos.item;
import static com.github.mvysny.kaributesting.v10.LocatorJ._find;
import static com.github.mvysny.kaributesting.v10.LocatorJ._get;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Section 19.1, View level: the screens mounted with Karibu, over ViewModels with a fake model. */
class ViewsTest extends TelaDeTeste {

    private final RelogioFalso relogio = new RelogioFalso(as("20:20"));
    private final BarramentoEventos barramento = new BarramentoEventos(Runnable::run);
    private final ConsultasDoPlantao consultas = mock(ConsultasDoPlantao.class);

    @Test
    @DisplayName("Painel: a fila na ordem do modelo e o C2 deslocado com o botão desabilitado (T10)")
    void painel() {
        when(consultas.filaAtual()).thenReturn(List.of(item("P11", Cor.LARANJA, as("20:15")),
                item("P08", Cor.LARANJA, as("20:20")), item("P07", Cor.VERDE, as("19:25"))));
        when(consultas.consultorios()).thenReturn(List.of(
                new SituacaoConsultorio(UUID.randomUUID(), "Consultório 1", EstadoConsultorio.LIVRE, null),
                new SituacaoConsultorio(UUID.randomUUID(), "Consultório 2", EstadoConsultorio.DESLOCADO, null)));

        abrir(new PainelFilaView(painelViewModel()));

        @SuppressWarnings("unchecked")
        Grid<LinhaFilaViewModel> grade = _get(Grid.class);
        assertThat(grade.getListDataView().getItems().map(LinhaFilaViewModel::senha))
                .containsExactly("P11", "P08", "P07");
        List<Button> chamar = _find(Button.class, spec -> spec.withText("Chamar próximo"));
        assertThat(chamar).extracting(Button::isEnabled).containsExactly(true, false);
        assertThat(_get(Span.class, spec -> spec.withText("Médico na emergência"))).isNotNull();
    }

    @Test
    @DisplayName("Painel: um evento de outra tela atualiza a grade sem recarregar a página")
    void painelAoVivo() {
        when(consultas.filaAtual()).thenReturn(List.of());
        when(consultas.consultorios()).thenReturn(List.of());
        abrir(new PainelFilaView(painelViewModel()));
        when(consultas.filaAtual()).thenReturn(List.of(item("P04", Cor.LARANJA, as("20:20"))));

        barramento.publicar(new EventoFila.PacienteClassificado(UUID.randomUUID()));
        idaEVolta();

        @SuppressWarnings("unchecked")
        Grid<LinhaFilaViewModel> grade = _get(Grid.class);
        assertThat(grade.getListDataView().getItems().map(LinhaFilaViewModel::senha)).containsExactly("P04");
        assertThat(_get(Span.class, spec -> spec.withText("Aguardando: 1"))).isNotNull();
    }

    @Test
    @DisplayName("Painel: o tique do relógio atualiza a espera da linha na grade que está na tela")
    void painelTiqueAtualizaLinha() {
        when(consultas.filaAtual()).thenReturn(List.of(item("P11", Cor.LARANJA, as("20:15"))));
        when(consultas.consultorios()).thenReturn(List.of());
        abrir(new PainelFilaView(painelViewModel()));
        @SuppressWarnings("unchecked")
        Grid<LinhaFilaViewModel> grade = _get(Grid.class);
        List<Object> atualizadas = new ArrayList<>();
        // The provider the grid holds now, after setItems: the one the browser is reading rows from.
        grade.getDataProvider().addDataProviderListener(evento -> {
            if (evento instanceof DataChangeEvent.DataRefreshEvent<?> refresh) {
                atualizadas.add(refresh.getItem());
            }
        });

        relogio.tique(Duration.ofMinutes(1));
        idaEVolta();

        assertThat(atualizadas).extracting(linha -> ((LinhaFilaViewModel) linha).senha()).containsExactly("P11");
    }

    @Test
    @DisplayName("TV: senha e consultório em destaque, e nenhum nome na tela (seção 18)")
    void tv() {
        when(consultas.ultimasChamadas()).thenReturn(List.of(
                new ChamadaRecente("P11", "Consultório 1", as("20:37")),
                new ChamadaRecente("P09", "Consultório 1", as("20:12"))));

        TvSalaEsperaView tv = abrir(new TvSalaEsperaView(new TvSalaEsperaViewModel(consultas, barramento,
                relogio)));

        assertThat(_get(Span.class, spec -> spec.withClasses("tv-senha")).getText()).isEqualTo("P11");
        assertThat(_get(Span.class, spec -> spec.withClasses("tv-consultorio")).getText()).isEqualTo("1");
        assertThat(_get(Span.class, spec -> spec.withText("P09 – 1"))).isNotNull();
        assertThat(tv.getElement().getOuterHTML()).doesNotContain("Sérgio").doesNotContain("LARANJA");
    }

    @Test
    @DisplayName("Triagem: o botão Classificar acompanha a validação do ViewModel")
    void triagem() {
        UUID p01 = UUID.randomUUID();
        when(consultas.aguardandoTriagem()).thenReturn(List.of(new ItemTriagem(p01, "P01", "Ana S.", as("18:40"))));
        when(consultas.filaAtual()).thenReturn(List.of());
        TriagemViewModel vm = new TriagemViewModel(consultas, mock(ServicoAtendimento.class), barramento, relogio);
        abrir(new TriagemView(vm));

        ButtonKt._click(_get(Button.class, spec -> spec.withText("P01 · Ana S. — chegou às 18:40")));
        idaEVolta();
        Button classificar = _get(Button.class, spec -> spec.withText("Classificar"));
        assertThat(classificar.isEnabled()).isFalse();

        HasValueUtilsKt._setValue(_get(TextArea.class, spec -> spec.withLabel("Queixa principal")), "febre");
        @SuppressWarnings("unchecked")
        RadioButtonGroup<Cor> cor = _get(RadioButtonGroup.class);
        HasValueUtilsKt._setValue(cor, Cor.AMARELO);
        idaEVolta();

        assertThat(classificar.isEnabled()).isTrue();
    }

    private PainelFilaViewModel painelViewModel() {
        UsuarioAtual usuario = mock(UsuarioAtual.class);
        when(usuario.atual()).thenReturn(new Operador(UUID.randomUUID(), "Dra. Helena", Perfil.MEDICO));
        when(consultas.alertasDeReavaliacao()).thenReturn(List.of());
        when(consultas.salaDeEmergencia()).thenReturn(List.of());
        return new PainelFilaViewModel(consultas, mock(ServicoChamadas.class), mock(ServicoConsultorios.class),
                mock(ServicoAtendimento.class), usuario, PoliticaTempoAlvo.PADRAO, RegrasDeChamada.PADRAO,
                barramento, relogio);
    }
}
