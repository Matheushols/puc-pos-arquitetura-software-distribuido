package br.pucminas.plantao.ui.views;

import br.pucminas.plantao.apresentacao.fila.AlertaViewModel;
import br.pucminas.plantao.apresentacao.observavel.ListaObservavel;
import br.pucminas.plantao.apresentacao.observavel.Propriedade;
import br.pucminas.plantao.apresentacao.triagem.PacienteParaTriagem;
import br.pucminas.plantao.apresentacao.triagem.TriagemViewModel;
import br.pucminas.plantao.modelo.entidades.Cor;
import br.pucminas.plantao.ui.componentes.Avisos;
import br.pucminas.plantao.ui.componentes.Selos;
import br.pucminas.plantao.ui.layout.LayoutPrincipal;
import br.pucminas.plantao.ui.vinculo.Vinculos;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.DetachEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.NumberField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.util.function.Function;

/** RF02 and RF03: the nurse picks a patient, classifies or reclassifies, and sees who is due for reassessment. */
@Route(value = "triagem", layout = LayoutPrincipal.class)
@PageTitle("Triagem · Plantão")
@RolesAllowed({"ENFERMEIRO", "COORDENADOR"})
public class TriagemView extends HorizontalLayout {

    private final TriagemViewModel vm;
    private final Vinculos vinculos = new Vinculos();

    public TriagemView(TriagemViewModel vm) {
        this.vm = vm;
        addClassName("triagem");
        setWidthFull();
        VerticalLayout listas = new VerticalLayout(
                new H3("Reavaliar agora"), lista(vm.alertas(), this::botaoDeAlerta),
                new H3("Aguardando triagem"), lista(vm.aguardandoTriagem(), this::botaoDePaciente),
                new H3("Na fila (reclassificar)"), lista(vm.naFila(), this::botaoDePaciente));
        listas.addClassName("listas-triagem");
        listas.setWidth("22rem");
        add(listas, formulario());
        vinculos.ao(vm.aviso(), Avisos::mostrar);
    }

    private <T> Div lista(ListaObservavel<T> itens,
                          Function<T, Button> botao) {
        Div caixa = new Div();
        caixa.addClassName("lista-pacientes");
        vinculos.lista(itens, lista -> {
            caixa.removeAll();
            lista.forEach(item -> caixa.add(botao.apply(item)));
        });
        return caixa;
    }

    private Button botaoDePaciente(PacienteParaTriagem paciente) {
        Button botao = new Button(paciente.rotulo() + " — " + paciente.detalhe(),
                clique -> vm.selecionar(paciente.atendimentoId()));
        botao.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        return botao;
    }

    private Button botaoDeAlerta(AlertaViewModel alerta) {
        Button botao = new Button(alerta.senha() + " · " + alerta.nomeExibicao() + " — " + alerta.texto(),
                Selos.cor(alerta.cor()), clique -> vm.selecionar(alerta.atendimentoId()));
        botao.addThemeVariants(ButtonVariant.LUMO_ERROR, ButtonVariant.LUMO_TERTIARY);
        return botao;
    }

    private VerticalLayout formulario() {
        H2 titulo = new H2();
        Span corAtual = new Span();
        Span semSelecao = new Span("Escolha um paciente na lista ao lado.");

        RadioButtonGroup<Cor> cor = new RadioButtonGroup<>("Cor da classificação");
        cor.setItems(Cor.values());
        cor.setRenderer(new ComponentRenderer<>(Selos::cor));
        cor.setRequiredIndicatorVisible(true);

        TextArea queixa = new TextArea("Queixa principal");
        queixa.setRequiredIndicatorVisible(true);
        queixa.setMaxLength(200);
        queixa.setWidthFull();

        IntegerField paSistolica = inteiro("PA sistólica (mmHg)");
        IntegerField paDiastolica = inteiro("PA diastólica (mmHg)");
        IntegerField frequencia = inteiro("Frequência cardíaca (bpm)");
        IntegerField saturacao = inteiro("Saturação (%)");
        NumberField temperatura = new NumberField("Temperatura (°C)");
        temperatura.setStep(0.1);
        IntegerField dor = inteiro("Dor (0 a 10)");
        FormLayout sinais = new FormLayout(paSistolica, paDiastolica, frequencia, saturacao, temperatura, dor);

        TextArea justificativa = new TextArea("Justificativa da reclassificação");
        justificativa.setRequiredIndicatorVisible(true);
        justificativa.setMaxLength(300);
        justificativa.setWidthFull();

        Button classificar = new Button("Classificar");
        classificar.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button reclassificar = new Button("Reclassificar");
        reclassificar.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button cancelar = new Button("Cancelar", clique -> vm.cancelar());

        VerticalLayout formulario = new VerticalLayout(titulo, corAtual, cor, queixa, sinais, justificativa,
                new HorizontalLayout(classificar, reclassificar, cancelar));
        formulario.addClassName("formulario-triagem");
        VerticalLayout area = new VerticalLayout(semSelecao, formulario);

        vinculos.texto(vm.selecionado(), titulo);
        vinculos.texto(vm.corAtual(), corAtual, atual -> atual == null ? "" : "Cor atual: " + atual.rotulo());
        vinculos.visivel(vm.comSelecao(), formulario);
        vinculos.ao(vm.comSelecao(), com -> semSelecao.setVisible(!Boolean.TRUE.equals(com)));
        vinculos.valor(vm.corEscolhida(), cor);
        vinculos.valor(vm.queixa(), queixa);
        vinculos.ao(vm.emReclassificacao(), sim -> queixa.setReadOnly(Boolean.TRUE.equals(sim)));
        vincularCampo(vm.paSistolica(), paSistolica, TriagemViewModel.PA_SISTOLICA);
        vincularCampo(vm.paDiastolica(), paDiastolica, TriagemViewModel.PA_DIASTOLICA);
        vincularCampo(vm.frequenciaCardiaca(), frequencia, TriagemViewModel.FREQUENCIA_CARDIACA);
        vincularCampo(vm.saturacao(), saturacao, TriagemViewModel.SATURACAO);
        vinculos.valor(vm.temperatura(), temperatura);
        vinculos.erro(vm.erros(), TriagemViewModel.TEMPERATURA, temperatura);
        vincularCampo(vm.dor(), dor, TriagemViewModel.DOR);
        vinculos.valor(vm.justificativa(), justificativa);
        vinculos.erro(vm.erros(), TriagemViewModel.QUEIXA, queixa);
        vinculos.erro(vm.erros(), TriagemViewModel.COR, cor);
        vinculos.erro(vm.erros(), TriagemViewModel.JUSTIFICATIVA, justificativa);
        vinculos.visivel(vm.emClassificacao(), sinais);
        vinculos.visivel(vm.exigeJustificativa(), justificativa);
        vinculos.visivel(vm.emClassificacao(), classificar);
        vinculos.visivel(vm.emReclassificacao(), reclassificar);
        vinculos.comando(vm.classificar(), classificar);
        vinculos.comando(vm.reclassificar(), reclassificar);
        return area;
    }

    private void vincularCampo(Propriedade<Integer> propriedade,
                               IntegerField campo, String nome) {
        vinculos.valor(propriedade, campo);
        vinculos.erro(vm.erros(), nome, campo);
    }

    private static IntegerField inteiro(String rotulo) {
        return new IntegerField(rotulo);
    }

    @Override
    protected void onAttach(AttachEvent evento) {
        vinculos.ativar(evento.getUI());
        vm.ativar();
    }

    @Override
    protected void onDetach(DetachEvent evento) {
        vinculos.desativar();
        vm.desativar();
    }
}
