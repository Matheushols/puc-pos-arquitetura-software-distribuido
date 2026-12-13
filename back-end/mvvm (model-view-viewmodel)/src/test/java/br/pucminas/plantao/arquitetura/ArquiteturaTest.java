package br.pucminas.plantao.arquitetura;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Section 13, dependency rules 1 to 4, plus T21 and T22: the rules are also shown failing on bad classes. */
class ArquiteturaTest {

    private static final String RAIZ = "br.pucminas.plantao";

    private static JavaClasses aplicacao;

    @BeforeAll
    static void importar() {
        aplicacao = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(RAIZ);
        assertThat(aplicacao).isNotEmpty();
    }

    // Rule 1: Vaadin stays in the View layer (the application class only switches push on).
    static final ArchRule SO_A_UI_CONHECE_O_VAADIN = noClasses()
            .that().resideOutsideOfPackages(RAIZ + ".ui..", RAIZ + ".seguranca..")
            .and().doNotHaveFullyQualifiedName(RAIZ + ".PlantaoApplication")
            .should().dependOnClassesThat().resideInAPackage("com.vaadin..")
            .as("só ui importa com.vaadin");

    // Rule 2: the ViewModel is plain Java that talks to the model's services, never to the database.
    static final ArchRule APRESENTACAO_SEM_VAADIN_NEM_BANCO = noClasses()
            .that().resideInAPackage(RAIZ + ".apresentacao..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "com.vaadin..", "org.springframework.data..", RAIZ + ".modelo.repositorios..")
            .as("apresentacao não importa com.vaadin, org.springframework.data nem modelo.repositorios");

    // Rule 3: the model knows neither the ViewModels nor the Views.
    static final ArchRule MODELO_NAO_CONHECE_A_TELA = noClasses()
            .that().resideInAPackage(RAIZ + ".modelo..")
            .should().dependOnClassesThat().resideInAnyPackage(RAIZ + ".apresentacao..", RAIZ + ".ui..")
            .as("modelo não importa apresentacao nem ui");

    // Rule 4: the View talks only to the ViewModel.
    static final ArchRule UI_SO_FALA_COM_O_VIEWMODEL = noClasses()
            .that().resideInAPackage(RAIZ + ".ui..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    RAIZ + ".modelo.servicos..", RAIZ + ".modelo.repositorios..")
            .as("ui não importa modelo.servicos nem modelo.repositorios");

    @Test
    @DisplayName("Regra 1: só ui importa com.vaadin")
    void regra1() {
        SO_A_UI_CONHECE_O_VAADIN.check(aplicacao);
    }

    @Test
    @DisplayName("Regra 2: apresentacao não importa Vaadin, Spring Data nem repositórios")
    void regra2() {
        APRESENTACAO_SEM_VAADIN_NEM_BANCO.check(aplicacao);
    }

    @Test
    @DisplayName("Regra 3: modelo não importa apresentacao nem ui")
    void regra3() {
        MODELO_NAO_CONHECE_A_TELA.check(aplicacao);
    }

    @Test
    @DisplayName("Regra 4: ui não importa modelo.servicos nem modelo.repositorios")
    void regra4() {
        UI_SO_FALA_COM_O_VIEWMODEL.check(aplicacao);
    }

    @Test
    @DisplayName("T21: uma classe de apresentacao que importa com.vaadin faz o ArchUnit falhar")
    void t21ViewModelComVaadin() {
        JavaClasses comViolacao = new ClassFileImporter()
                .importPackages(RAIZ + ".arquitetura.violacoes.apresentacao");
        ArchRule regra = noClasses().that().resideInAPackage("..violacoes.apresentacao..")
                .should().dependOnClassesThat().resideInAnyPackage("com.vaadin..");

        assertThatThrownBy(() -> regra.check(comViolacao))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("ViewModelComVaadin")
                .hasMessageContaining("com.vaadin.flow.component.UI");
    }

    @Test
    @DisplayName("T22: uma classe de ui que importa modelo.servicos faz o ArchUnit falhar")
    void t22ViewChamaServico() {
        JavaClasses comViolacao = new ClassFileImporter().importPackages(RAIZ + ".arquitetura.violacoes.ui");
        ArchRule regra = noClasses().that().resideInAPackage("..violacoes.ui..")
                .should().dependOnClassesThat().resideInAnyPackage(RAIZ + ".modelo.servicos..");

        assertThatThrownBy(() -> regra.check(comViolacao))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("ViewQueChamaServico")
                .hasMessageContaining("ServicoChamadas");
    }
}
