package br.pucminas.plantao.ui.vinculo;

import br.pucminas.plantao.apresentacao.observavel.Assinatura;
import br.pucminas.plantao.apresentacao.observavel.Comando;
import br.pucminas.plantao.apresentacao.observavel.ListaObservavel;
import br.pucminas.plantao.apresentacao.observavel.Propriedade;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasEnabled;
import com.vaadin.flow.component.HasText;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.HasValidation;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.UIDetachedException;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.shared.Registration;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Section 10.2: the adapter between the ViewModel's observable properties and the Vaadin components, in one place.
 * The View declares the bindings once; they start when the View is attached and stop when it is detached.
 * Changes may come from any thread (another screen's event, the clock), so every change to a component goes
 * through {@code ui.access}, and server push sends the difference to the browser. The ViewModel never calls
 * {@code ui.access}: it does not know Vaadin exists.
 */
public final class Vinculos {

    private final List<Function<UI, Assinatura>> declaracoes = new ArrayList<>();
    private final List<Assinatura> ativas = new ArrayList<>();
    private UI ui;

    /** One-way: whenever the property changes, the effect runs on the screen. */
    public <T> void ao(Propriedade<T> propriedade, Consumer<T> efeito) {
        declarar(tela -> {
            efeito.accept(propriedade.get());
            Assinatura assinatura = propriedade.observar(valor -> naTela(tela, () -> efeito.accept(valor)));
            return assinatura;
        });
    }

    public <T> void texto(Propriedade<T> propriedade, HasText alvo) {
        texto(propriedade, alvo, valor -> valor == null ? "" : String.valueOf(valor));
    }

    public <T> void texto(Propriedade<T> propriedade, HasText alvo, Function<T, String> formato) {
        ao(propriedade, valor -> alvo.setText(formato.apply(valor)));
    }

    public void habilitado(Propriedade<Boolean> propriedade, HasEnabled alvo) {
        ao(propriedade, valor -> alvo.setEnabled(Boolean.TRUE.equals(valor)));
    }

    public void visivel(Propriedade<Boolean> propriedade, Component alvo) {
        ao(propriedade, valor -> alvo.setVisible(Boolean.TRUE.equals(valor)));
    }

    /** Two-way: what the person types goes to the ViewModel, and what the ViewModel sets shows in the field. */
    public <T> void valor(Propriedade<T> propriedade, HasValue<?, T> campo) {
        declarar(tela -> {
            mostrar(campo, propriedade.get());
            Registration digitacao = campo.addValueChangeListener(evento -> {
                if (evento.isFromClient()) {
                    propriedade.definir(evento.getValue());
                }
            });
            Assinatura assinatura = propriedade.observar(valor -> naTela(tela, () -> mostrar(campo, valor)));
            return () -> {
                digitacao.remove();
                assinatura.cancelar();
            };
        });
    }

    /** The button fires the command and is enabled exactly when the command is. */
    public void comando(Comando comando, Button botao) {
        habilitado(comando.habilitado(), botao);
        declarar(tela -> {
            Registration clique = botao.addClickListener(evento -> comando.executar());
            return clique::remove;
        });
    }

    /** Section 17: the message of the ViewModel's error map, beside the field it belongs to. */
    public void erro(Propriedade<Map<String, String>> erros, String campo, HasValidation alvo) {
        ao(erros, mapa -> {
            String mensagem = mapa == null ? null : mapa.get(campo);
            alvo.setErrorMessage(mensagem);
            alvo.setInvalid(mensagem != null);
        });
    }

    public <T> void lista(ListaObservavel<T> lista, Consumer<List<T>> efeito) {
        declarar(tela -> {
            efeito.accept(lista.itens());
            return lista.observar(itens -> naTela(tela, () -> efeito.accept(itens)));
        });
    }

    /**
     * Section 9.1: besides the list itself, every item's properties. When one of them changes (a minute passed
     * for that patient), only that item is refreshed on the screen.
     */
    public <T> void itens(ListaObservavel<T> lista, Function<T, List<Propriedade<?>>> propriedades,
                          Consumer<T> aoMudarItem) {
        declarar(tela -> {
            List<Assinatura> dosItens = new ArrayList<>();
            Consumer<List<T>> observarItens = itens -> {
                dosItens.forEach(Assinatura::cancelar);
                dosItens.clear();
                for (T item : itens) {
                    for (Propriedade<?> propriedade : propriedades.apply(item)) {
                        dosItens.add(propriedade.observar(valor -> naTela(tela, () -> aoMudarItem.accept(item))));
                    }
                }
            };
            observarItens.accept(lista.itens());
            Assinatura daLista = lista.observar(observarItens);
            return () -> {
                daLista.cancelar();
                dosItens.forEach(Assinatura::cancelar);
            };
        });
    }

    public void ativar(UI tela) {
        desativar();
        this.ui = tela;
        declaracoes.forEach(declaracao -> ativas.add(declaracao.apply(tela)));
    }

    public void desativar() {
        ativas.forEach(Assinatura::cancelar);
        ativas.clear();
        this.ui = null;
    }

    public int quantidadeAtiva() {
        return ativas.size();
    }

    private void declarar(Function<UI, Assinatura> declaracao) {
        declaracoes.add(declaracao);
        if (ui != null) {
            ativas.add(declaracao.apply(ui));
        }
    }

    private static <T> void mostrar(HasValue<?, T> campo, T valor) {
        T mostrado = valor == null ? campo.getEmptyValue() : valor;
        if (!Objects.equals(campo.getValue(), mostrado)) {
            campo.setValue(mostrado);
        }
    }

    private static void naTela(UI tela, Runnable mudanca) {
        try {
            tela.access(mudanca::run);
        } catch (UIDetachedException fechada) {
            // The tab was closed between the change and the update: nothing left to show it on.
        }
    }
}
