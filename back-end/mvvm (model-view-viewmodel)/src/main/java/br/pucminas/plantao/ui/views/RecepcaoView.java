package br.pucminas.plantao.ui.views;

import br.pucminas.plantao.apresentacao.triagem.RecepcaoViewModel;
import br.pucminas.plantao.ui.componentes.Avisos;
import br.pucminas.plantao.ui.layout.LayoutPrincipal;
import br.pucminas.plantao.ui.vinculo.Vinculos;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.DetachEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

/** RF01: the reception desk. Search by CPF, register the arrival, hand out the ticket. */
@Route(value = "recepcao", layout = LayoutPrincipal.class)
@PageTitle("Recepção · Plantão")
@RolesAllowed({"RECEPCAO", "COORDENADOR"})
public class RecepcaoView extends VerticalLayout {

    private final RecepcaoViewModel vm;
    private final Vinculos vinculos = new Vinculos();

    public RecepcaoView(RecepcaoViewModel vm) {
        this.vm = vm;
        addClassName("recepcao");

        TextField cpf = new TextField("CPF");
        cpf.setValueChangeMode(ValueChangeMode.EAGER);
        cpf.setPlaceholder("Somente números");
        Button buscar = new Button("Buscar");
        TextField nome = new TextField("Nome completo");
        nome.setValueChangeMode(ValueChangeMode.EAGER);
        nome.setRequiredIndicatorVisible(true);
        TextField nomeSocial = new TextField("Nome social");
        DatePicker nascimento = new DatePicker("Nascimento");
        TextField cns = new TextField("Cartão Nacional de Saúde");
        Span encontrado = new Span();
        encontrado.addClassName("dica");
        Button registrar = new Button("Registrar chegada");
        registrar.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button novo = new Button("Novo atendimento");

        Span senha = new Span();
        senha.addClassName("senha-gerada");
        Div cartaoSenha = new Div(new Span("Senha do paciente"), senha);
        cartaoSenha.addClassName("cartao-senha");
        Span aguardando = new Span();

        HorizontalLayout busca = new HorizontalLayout(cpf, buscar);
        busca.setAlignItems(Alignment.BASELINE);
        add(new H2("Recepção"), aguardando, busca, encontrado,
                new FormLayout(nome, nomeSocial, nascimento, cns), new HorizontalLayout(registrar, novo),
                cartaoSenha);

        vinculos.valor(vm.cpf(), cpf);
        vinculos.erro(vm.erros(), RecepcaoViewModel.CPF, cpf);
        vinculos.valor(vm.nome(), nome);
        vinculos.valor(vm.nomeSocial(), nomeSocial);
        vinculos.valor(vm.nascimento(), nascimento);
        vinculos.valor(vm.cns(), cns);
        vinculos.texto(vm.pacienteEncontrado(), encontrado);
        vinculos.texto(vm.senhaGerada(), senha);
        vinculos.ao(vm.senhaGerada(), gerada -> cartaoSenha.setVisible(gerada != null && !gerada.isEmpty()));
        vinculos.texto(vm.aguardandoTriagem(), aguardando, n -> "Aguardando triagem: " + n);
        vinculos.comando(vm.buscar(), buscar);
        vinculos.comando(vm.registrar(), registrar);
        vinculos.comando(vm.novoAtendimento(), novo);
        vinculos.ao(vm.aviso(), Avisos::mostrar);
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
