package br.pucminas.navalha.arquitetura;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Section 13, dependency rules 1 to 3, plus T24 and T25: each rule is also shown failing on a bad class. */
class ArquiteturaTest {

    private static final String RAIZ = "br.pucminas.navalha";

    private static JavaClasses aplicacao;

    @BeforeAll
    static void importar() {
        aplicacao = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(RAIZ);
        assertThat(aplicacao).isNotEmpty();
    }

    // Rule 1: the model knows nothing about HTTP or the View.
    static final ArchRule MODELO_NAO_CONHECE_A_WEB = noClasses()
            .that().resideInAPackage(RAIZ + ".modelo..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    RAIZ + ".web..", "org.springframework.web..", "org.springframework.ui..", "jakarta.servlet..")
            .as("modelo não depende de web, de org.springframework.web nem de org.springframework.ui");

    // Rule 2: controllers talk only to the model's services.
    static final ArchRule WEB_NAO_USA_REPOSITORIOS = noClasses()
            .that().resideInAPackage(RAIZ + "..web..")
            .should().dependOnClassesThat().resideInAPackage(RAIZ + ".modelo.repositorios..")
            .as("web não depende de modelo.repositorios");

    // Rule 3: what the View receives are records that never reach an entity.
    static final ArchRule TELA_SEM_ENTIDADES = noClasses()
            .that().resideInAPackage(RAIZ + "..web.tela..")
            .should().dependOnClassesThat().resideInAPackage(RAIZ + ".modelo.entidades..")
            .as("web.tela não depende de modelo.entidades");

    static final ArchRule TELA_SO_RECORDS = classes()
            .that().resideInAPackage(RAIZ + ".web.tela..").and().areTopLevelClasses()
            .and().doNotHaveSimpleName("Formatos").and().doNotHaveSimpleName("Rotulos")
            .should().beRecords()
            .as("os dados de tela são records");

    @Test
    @DisplayName("Regra 1: modelo não conhece a web")
    void regra1() {
        MODELO_NAO_CONHECE_A_WEB.check(aplicacao);
    }

    @Test
    @DisplayName("Regra 2: web não usa repositórios")
    void regra2() {
        WEB_NAO_USA_REPOSITORIOS.check(aplicacao);
    }

    @Test
    @DisplayName("Regra 3: dados de tela são records sem entidades")
    void regra3() {
        TELA_SEM_ENTIDADES.check(aplicacao);
        TELA_SO_RECORDS.check(aplicacao);
    }

    @Test
    @DisplayName("T24: um controller que importa um repositório faz o ArchUnit falhar")
    void t24ControllerComRepositorio() {
        JavaClasses comViolacao = new ClassFileImporter().importPackages(RAIZ + ".arquitetura.violacoes.web");

        assertThatThrownBy(() -> WEB_NAO_USA_REPOSITORIOS.check(comViolacao))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("ControllerQueUsaRepositorio")
                .hasMessageContaining("AgendamentoRepository");
    }

    @Test
    @DisplayName("T25: um dado de tela que carrega uma entidade JPA faz o ArchUnit falhar")
    void t25TelaComEntidade() {
        JavaClasses comViolacao = new ClassFileImporter().importPackages(RAIZ + ".arquitetura.violacoes.web.tela");

        assertThatThrownBy(() -> TELA_SEM_ENTIDADES.check(comViolacao))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("TelaComEntidade")
                .hasMessageContaining("Agendamento");
    }
}
