package br.pucminas.plantao.ui.views;

import br.pucminas.plantao.apresentacao.fila.AlertaViewModel;
import br.pucminas.plantao.apresentacao.fila.LinhaEmergenciaViewModel;
import br.pucminas.plantao.apresentacao.fila.LinhaFilaViewModel;
import br.pucminas.plantao.apresentacao.fila.PainelFilaViewModel;
import br.pucminas.plantao.modelo.entidades.Cor;
import br.pucminas.plantao.modelo.entidades.Desfecho;
import br.pucminas.plantao.ui.componentes.Avisos;
import br.pucminas.plantao.ui.componentes.Cabecalho;
import br.pucminas.plantao.ui.componentes.Consultorios;
import br.pucminas.plantao.ui.componentes.DialogoChamadaForaDaOrdem;
import br.pucminas.plantao.ui.componentes.Selos;
import br.pucminas.plantao.ui.layout.LayoutPrincipal;
import br.pucminas.plantao.ui.vinculo.Vinculos;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.DetachEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.util.List;

/**
 * Section 10.1: the staff panel. No business rule here: it lays out components and binds them to the
 * ViewModel's properties and commands.
 */
@Route(value = "painel", layout = LayoutPrincipal.class)
@PageTitle("Painel da equipe · Plantão")
@RolesAllowed({"MEDICO", "COORDENADOR"})
public class PainelFilaView extends VerticalLayout {

    private final PainelFilaViewModel vm;
    private final Vinculos vinculos = new Vinculos();

    public PainelFilaView(PainelFilaViewModel vm) {
        this.vm = vm;
        addClassName("painel");
        Grid<LinhaFilaViewModel> grade = grade();
        add(Cabecalho.contadores(vm.totalAguardando(), vm.maiorEspera(), vm.contagemPorCor()), filtro(),
                emergencia(), alertas(), new H2("Fila"), grade, new H2("Consultórios"), Consultorios.de(vm));

        vinculos.lista(vm.fila(), grade::setItems);
        // Looked up on each change: every setItems replaces the grid's data provider.
        vinculos.itens(vm.fila(), linha -> List.of(linha.textoEspera(), linha.situacao(), linha.cor()),
                linha -> grade.getDataProvider().refreshItem(linha));
        vinculos.ao(vm.aviso(), Avisos::mostrar);
    }

    private Grid<LinhaFilaViewModel> grade() {
        Grid<LinhaFilaViewModel> grade = new Grid<>();
        grade.addClassName("fila");
        grade.addThemeVariants(GridVariant.LUMO_ROW_STRIPES, GridVariant.LUMO_COMPACT);
        grade.setAllRowsVisible(true);
        grade.addColumn(LinhaFilaViewModel::senha).setHeader("Senha").setAutoWidth(true).setFlexGrow(0);
        grade.addColumn(LinhaFilaViewModel::nomeExibicao).setHeader("Paciente").setAutoWidth(true);
        grade.addComponentColumn(linha -> Selos.cor(linha.cor().get())).setHeader("Cor").setAutoWidth(true);
        grade.addColumn(linha -> linha.queixa().get()).setHeader("Queixa").setFlexGrow(1);
        grade.addComponentColumn(linha -> Selos.espera(linha.textoEspera().get(), linha.situacao().get()))
                .setHeader("Espera").setAutoWidth(true);
        grade.addComponentColumn(this::chamarForaDaOrdem).setAutoWidth(true).setFlexGrow(0);
        grade.setPartNameGenerator(linha -> Selos.parte(linha.situacao().get()));
        if (vm.podeVerHistorico()) {
            grade.addItemDoubleClickListener(clique -> getUI().ifPresent(ui ->
                    ui.navigate(HistoricoView.class, clique.getItem().atendimentoId().toString())));
        }
        return grade;
    }

    private Button chamarForaDaOrdem(LinhaFilaViewModel linha) {
        Button chamar = new Button("Chamar…", clique -> new DialogoChamadaForaDaOrdem(vm, linha).open());
        chamar.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        return chamar;
    }

    private Select<Cor> filtro() {
        Select<Cor> filtro = new Select<>();
        filtro.setLabel("Mostrar");
        filtro.setItems(Cor.LARANJA, Cor.AMARELO, Cor.VERDE, Cor.AZUL);
        filtro.setEmptySelectionAllowed(true);
        filtro.setEmptySelectionCaption("Todas as cores");
        filtro.setItemLabelGenerator(cor -> cor == null ? "Todas as cores" : cor.rotulo());
        vinculos.valor(vm.filtroCor(), filtro);
        return filtro;
    }

    /** RN02: the red patients, apart from the queue. */
    private Div emergencia() {
        Div faixa = new Div();
        faixa.addClassName("faixa-emergencia");
        vinculos.lista(vm.salaDeEmergencia(), linhas -> {
            faixa.removeAll();
            faixa.setVisible(!linhas.isEmpty());
            faixa.add(new Span("Sala de emergência"));
            linhas.forEach(linha -> faixa.add(linhaDaEmergencia(linha)));
        });
        return faixa;
    }

    private Div linhaDaEmergencia(LinhaEmergenciaViewModel linha) {
        Div div = new Div(Selos.cor(Cor.VERMELHO), new Span(linha.senha() + " · " + linha.nomeExibicao() + " · "
                + linha.desde()));
        for (Desfecho desfecho : new Desfecho[]{Desfecho.ALTA, Desfecho.INTERNACAO, Desfecho.TRANSFERENCIA}) {
            Button encerrar = new Button(desfecho.rotulo(),
                    clique -> vm.encerrarEmergencia(linha.atendimentoId(), desfecho).executar());
            encerrar.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_TERTIARY);
            div.add(encerrar);
        }
        div.addClassName("linha-emergencia");
        return div;
    }

    /** RN06: who passed the target and waits for a new assessment at triage. */
    private Div alertas() {
        Div caixa = new Div();
        caixa.addClassName("alertas");
        vinculos.lista(vm.alertas(), lista -> {
            caixa.removeAll();
            caixa.setVisible(!lista.isEmpty());
            lista.forEach(alerta -> caixa.add(linhaDeAlerta(alerta)));
        });
        return caixa;
    }

    private static Div linhaDeAlerta(AlertaViewModel alerta) {
        Div linha = new Div(Selos.cor(alerta.cor()),
                new Span(alerta.senha() + " · " + alerta.nomeExibicao() + " · " + alerta.texto()));
        linha.addClassName("alerta");
        return linha;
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
