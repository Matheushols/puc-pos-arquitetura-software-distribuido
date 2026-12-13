package br.pucminas.plantao.ui.views;

import br.pucminas.plantao.apresentacao.indicadores.IndicadoresViewModel;
import br.pucminas.plantao.apresentacao.indicadores.LinhaIndicador;
import br.pucminas.plantao.ui.componentes.Selos;
import br.pucminas.plantao.ui.layout.LayoutPrincipal;
import br.pucminas.plantao.ui.vinculo.Vinculos;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.DetachEvent;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

/** RF10: the coordinator's indicators, live while patients are called. */
@Route(value = "indicadores", layout = LayoutPrincipal.class)
@PageTitle("Indicadores · Plantão")
@RolesAllowed("COORDENADOR")
public class IndicadoresView extends VerticalLayout {

    private final IndicadoresViewModel vm;
    private final Vinculos vinculos = new Vinculos();

    public IndicadoresView(IndicadoresViewModel vm) {
        this.vm = vm;
        addClassName("indicadores");
        DatePicker dia = new DatePicker("Dia do plantão");
        Grid<LinhaIndicador> grade = new Grid<>();
        grade.setAllRowsVisible(true);
        grade.addComponentColumn(linha -> Selos.cor(linha.cor())).setHeader("Cor");
        grade.addColumn(LinhaIndicador::atendidos).setHeader("Atendidos");
        grade.addColumn(LinhaIndicador::esperaMedia).setHeader("Espera média");
        grade.addColumn(LinhaIndicador::noPrazo).setHeader("No tempo-alvo");
        Span atendidos = new Span();
        Span noPrazo = new Span();
        Span maiorEspera = new Span();
        add(new H2("Indicadores do plantão"), dia, grade, atendidos, noPrazo, maiorEspera);

        vinculos.valor(vm.dia(), dia);
        vinculos.lista(vm.porCor(), grade::setItems);
        vinculos.texto(vm.atendidos(), atendidos, total -> "Total atendido: " + total);
        vinculos.texto(vm.percentualNoPrazo(), noPrazo, texto -> "No tempo-alvo: " + texto);
        vinculos.texto(vm.maiorEspera(), maiorEspera, texto -> "Maior espera do plantão: " + texto);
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
