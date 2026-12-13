package br.pucminas.plantao.ui;

import br.pucminas.plantao.apresentacao.observavel.Comando;
import br.pucminas.plantao.apresentacao.observavel.Propriedade;
import br.pucminas.plantao.ui.vinculo.Vinculos;
import com.github.mvysny.kaributesting.v10.ButtonKt;
import com.github.mvysny.kaributesting.v10.HasValueUtilsKt;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.TextField;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/** Section 10.2: the binding adapter, on a simulated Vaadin UI. */
class VinculosTest extends TelaDeTeste {

    @Test
    @DisplayName("Uma mudança vinda de outra thread chega ao componente pelo ui.access")
    void mudancaDeOutraThread() throws Exception {
        Propriedade<String> senha = new Propriedade<>("P01");
        Span alvo = new Span();
        Vinculos vinculos = new Vinculos();
        vinculos.texto(senha, alvo);
        vinculos.ativar(UI.getCurrent());
        assertThat(alvo.getText()).isEqualTo("P01");

        CompletableFuture.runAsync(() -> senha.definir("P11")).get();
        idaEVolta();

        assertThat(alvo.getText()).isEqualTo("P11");
    }

    @Test
    @DisplayName("Vínculo de mão dupla: o campo digitado vai para a propriedade e vice-versa")
    void maoDupla() {
        Propriedade<String> queixa = new Propriedade<>("");
        TextField campo = new TextField();
        Vinculos vinculos = new Vinculos();
        vinculos.valor(queixa, campo);
        vinculos.ativar(UI.getCurrent());

        HasValueUtilsKt._setValue(campo, "febre");
        assertThat(queixa.get()).isEqualTo("febre");

        queixa.definir("febre alta");
        idaEVolta();
        assertThat(campo.getValue()).isEqualTo("febre alta");
    }

    @Test
    @DisplayName("Comando: o botão segue o habilitado e o clique executa")
    void comando() {
        AtomicInteger cliques = new AtomicInteger();
        Propriedade<Boolean> habilitado = new Propriedade<>(false);
        Button botao = new Button("Chamar próximo");
        Vinculos vinculos = new Vinculos();
        vinculos.comando(Comando.de(cliques::incrementAndGet, habilitado), botao);
        vinculos.ativar(UI.getCurrent());
        assertThat(botao.isEnabled()).isFalse();

        habilitado.definir(true);
        idaEVolta();
        ButtonKt._click(botao);

        assertThat(cliques).hasValue(1);
    }

    @Test
    @DisplayName("Erro do ViewModel aparece no campo certo")
    void erroNoCampo() {
        Propriedade<Map<String, String>> erros = new Propriedade<>(Map.of());
        TextField campo = new TextField();
        Vinculos vinculos = new Vinculos();
        vinculos.erro(erros, "queixa", campo);
        vinculos.ativar(UI.getCurrent());

        erros.definir(Map.of("queixa", "Informe a queixa principal"));
        idaEVolta();

        assertThat(campo.isInvalid()).isTrue();
        assertThat(campo.getErrorMessage()).isEqualTo("Informe a queixa principal");
    }

    @Test
    @DisplayName("Seção 9.4: desativado, o vínculo solta os ouvintes da propriedade")
    void desativarSoltaOsOuvintes() {
        Propriedade<String> senha = new Propriedade<>("P01");
        Vinculos vinculos = new Vinculos();
        vinculos.texto(senha, new Span());
        vinculos.ativar(UI.getCurrent());
        assertThat(senha.quantidadeDeOuvintes()).isEqualTo(1);

        vinculos.desativar();

        assertThat(senha.quantidadeDeOuvintes()).isZero();
    }
}
