package br.pucminas.plantao.ui.componentes;

import br.pucminas.plantao.apresentacao.fila.ConsultorioViewModel;
import br.pucminas.plantao.apresentacao.fila.LinhaFilaViewModel;
import br.pucminas.plantao.apresentacao.fila.PainelFilaViewModel;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextField;

/** RN09: calling a patient out of the queue order asks for the room and the reason. */
public final class DialogoChamadaForaDaOrdem extends Dialog {

    public DialogoChamadaForaDaOrdem(PainelFilaViewModel vm, LinhaFilaViewModel linha) {
        setHeaderTitle("Chamar " + linha.senha() + " fora da ordem");
        Select<ConsultorioViewModel> consultorio = new Select<>();
        consultorio.setLabel("Consultório");
        consultorio.setItemLabelGenerator(ConsultorioViewModel::nome);
        consultorio.setItems(vm.consultoriosLivres());
        TextField motivo = new TextField("Motivo");
        motivo.setPlaceholder("Ex.: paciente pediátrico, o consultório 1 é o pediátrico");
        motivo.setWidthFull();
        add(consultorio, motivo);

        Button chamar = new Button("Chamar", clique -> {
            vm.chamarEspecifico(consultorio.getValue().id(), linha.atendimentoId(), motivo.getValue()).executar();
            close();
        });
        chamar.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        chamar.setEnabled(false);
        consultorio.addValueChangeListener(escolha -> chamar.setEnabled(escolha.getValue() != null));
        getFooter().add(new Button("Cancelar", clique -> close()), chamar);
    }
}
