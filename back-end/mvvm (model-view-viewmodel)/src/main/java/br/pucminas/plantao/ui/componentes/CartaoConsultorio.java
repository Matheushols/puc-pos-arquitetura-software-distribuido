package br.pucminas.plantao.ui.componentes;

import br.pucminas.plantao.apresentacao.fila.ConsultorioViewModel;
import br.pucminas.plantao.modelo.entidades.Desfecho;
import br.pucminas.plantao.ui.vinculo.ComponenteVinculado;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;

/** One room: its state, its patient, and the buttons the ViewModel enables. */
public final class CartaoConsultorio extends ComponenteVinculado {

    public CartaoConsultorio(ConsultorioViewModel vm) {
        addClassName("cartao-consultorio");
        Span estado = new Span();
        Span paciente = new Span();
        Span desde = new Span();
        estado.addClassName("estado");
        paciente.addClassName("paciente");
        desde.addClassName("desde");

        Button chamar = botao("Chamar próximo", ButtonVariant.LUMO_PRIMARY);
        Button chamarDeNovo = botao("Chamar de novo", ButtonVariant.LUMO_CONTRAST);
        Button compareceu = botao("Compareceu", ButtonVariant.LUMO_SUCCESS);
        Button naoCompareceu = botao("Não compareceu", ButtonVariant.LUMO_ERROR);
        Div chamada = new Div(chamarDeNovo, compareceu, naoCompareceu);
        Div encerramento = new Div();
        for (Desfecho desfecho : new Desfecho[]{Desfecho.ALTA, Desfecho.INTERNACAO, Desfecho.TRANSFERENCIA}) {
            Button encerrar = botao(desfecho.rotulo(), ButtonVariant.LUMO_TERTIARY);
            vinculos.comando(vm.encerrar(desfecho), encerrar);
            encerramento.add(encerrar);
        }
        chamada.addClassName("acoes");
        encerramento.addClassName("acoes");

        add(new H3(vm.nome()), estado, paciente, desde, chamar, chamada, encerramento);

        vinculos.texto(vm.textoEstado(), estado);
        vinculos.texto(vm.pacienteAtual(), paciente);
        vinculos.texto(vm.desde(), desde);
        vinculos.ao(vm.estado(), atual -> getElement().setAttribute("estado", atual.name().toLowerCase()));
        vinculos.comando(vm.chamarProximo(), chamar);
        vinculos.comando(vm.chamarNovamente(), chamarDeNovo);
        vinculos.comando(vm.registrarComparecimento(), compareceu);
        vinculos.comando(vm.registrarNaoComparecimento(), naoCompareceu);
        vinculos.visivel(vm.aguardandoPaciente(), chamada);
        vinculos.visivel(vm.emAtendimento(), encerramento);

        if (vm.gerencia()) {
            add(gestao(vm));
        }
    }

    private Div gestao(ConsultorioViewModel vm) {
        Button abrir = botao("Abrir", ButtonVariant.LUMO_TERTIARY);
        Button fechar = botao("Fechar", ButtonVariant.LUMO_TERTIARY);
        Button deslocar = botao("Médico para a emergência", ButtonVariant.LUMO_TERTIARY);
        Button retornar = botao("Médico voltou", ButtonVariant.LUMO_TERTIARY);
        vinculos.comando(vm.abrir(), abrir);
        vinculos.comando(vm.fechar(), fechar);
        vinculos.comando(vm.deslocar(), deslocar);
        vinculos.comando(vm.retornar(), retornar);
        Div gestao = new Div(abrir, fechar, deslocar, retornar);
        gestao.addClassNames("acoes", "gestao");
        return gestao;
    }

    private static Button botao(String texto, ButtonVariant variante) {
        Button botao = new Button(texto);
        botao.addThemeVariants(variante, ButtonVariant.LUMO_SMALL);
        return botao;
    }
}
