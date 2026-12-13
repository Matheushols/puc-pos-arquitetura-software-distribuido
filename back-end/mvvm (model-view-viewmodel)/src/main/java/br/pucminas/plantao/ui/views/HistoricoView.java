package br.pucminas.plantao.ui.views;

import br.pucminas.plantao.apresentacao.historico.HistoricoViewModel;
import br.pucminas.plantao.apresentacao.historico.LinhaHistorico;
import br.pucminas.plantao.ui.layout.LayoutPrincipal;
import br.pucminas.plantao.ui.vinculo.Vinculos;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.DetachEvent;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEvent;
import com.vaadin.flow.router.HasUrlParameter;
import com.vaadin.flow.router.NotFoundException;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.util.UUID;

/** RF11: the full history of one visit, opened by the coordinator from the panel. */
@Route(value = "atendimento", layout = LayoutPrincipal.class)
@PageTitle("Histórico do atendimento · Plantão")
@RolesAllowed("COORDENADOR")
public class HistoricoView extends VerticalLayout implements HasUrlParameter<String> {

    private final HistoricoViewModel vm;
    private final Vinculos vinculos = new Vinculos();

    public HistoricoView(HistoricoViewModel vm) {
        this.vm = vm;
        addClassName("historico");
        H2 titulo = new H2();
        Span paciente = new Span();
        Span documentos = new Span();
        Span situacao = new Span();
        Grid<LinhaHistorico> linhas = new Grid<>();
        linhas.setAllRowsVisible(true);
        linhas.addColumn(LinhaHistorico::quando).setHeader("Quando").setAutoWidth(true).setFlexGrow(0);
        linhas.addColumn(LinhaHistorico::oQue).setHeader("O quê").setAutoWidth(true);
        linhas.addColumn(LinhaHistorico::quem).setHeader("Quem").setAutoWidth(true);
        linhas.addColumn(LinhaHistorico::detalhe).setHeader("Detalhe").setFlexGrow(1);
        add(titulo, paciente, documentos, situacao, linhas);

        vinculos.texto(vm.titulo(), titulo);
        vinculos.texto(vm.paciente(), paciente);
        vinculos.texto(vm.documentos(), documentos);
        vinculos.texto(vm.situacao(), situacao, texto -> "Situação: " + texto);
        vinculos.lista(vm.linhas(), linhas::setItems);
    }

    @Override
    public void setParameter(BeforeEvent evento, String atendimentoId) {
        try {
            vm.carregar(UUID.fromString(atendimentoId));
        } catch (IllegalArgumentException invalido) {
            throw new NotFoundException();
        }
    }

    @Override
    protected void onAttach(AttachEvent evento) {
        vinculos.ativar(evento.getUI());
    }

    @Override
    protected void onDetach(DetachEvent evento) {
        vinculos.desativar();
    }
}
