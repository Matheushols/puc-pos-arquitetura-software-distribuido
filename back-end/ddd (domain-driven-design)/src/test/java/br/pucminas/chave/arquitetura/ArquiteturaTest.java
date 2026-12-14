package br.pucminas.chave.arquitetura;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.jmolecules.archunit.JMoleculesDddRules;
import org.jmolecules.ddd.annotation.ValueObject;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Section 21: the building blocks of DDD and the layers of each module, checked on every build. */
@AnalyzeClasses(packages = "br.pucminas.chave", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaTest {

    /** jMolecules: aggregates reference each other by id, entities belong to one aggregate, VOs hold no entity. */
    @ArchTest
    static final ArchRule regrasDoJMolecules = JMoleculesDddRules.all();

    @ArchTest
    static final ArchRule t22RepositoriosSoDeRaizes = RegrasDdd.repositoriosSoDeRaizesDeAgregado();

    @ArchTest
    static final ArchRule dominioNaoConheceAsOutrasCamadas = noClasses()
            .that().resideInAPackage("..dominio..")
            .should().dependOnClassesThat().resideInAnyPackage("..aplicacao..", "..infraestrutura..", "..api..",
                    "..plataforma..")
            .because("o domínio é o centro: as outras camadas dependem dele, nunca o contrário");

    @ArchTest
    static final ArchRule dominioNaoConheceFrameworks = noClasses()
            .that().resideInAnyPackage("..dominio..", "br.pucminas.chave.comum..", "br.pucminas.chave.linguagem..")
            .and().doNotHaveSimpleName("package-info")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework..", "jakarta.persistence..",
                    "java.sql..", "com.fasterxml.jackson.databind..")
            .because("o modelo fala a linguagem do negócio, sem web, banco ou injeção");

    @ArchTest
    static final ArchRule objetosDeValorSaoImutaveis = fields()
            .that().areDeclaredInClassesThat().areAnnotatedWith(ValueObject.class)
            .and().areNotStatic()
            .should().beFinal()
            .because("um objeto de valor não muda: troca-se por outro");

    @Test
    void t22RepositorioDeEntidadeInternaEhRecusado() {
        JavaClasses fixture = new ClassFileImporter().importPackages("br.pucminas.chave.arquitetura.fixtures");

        assertThatThrownBy(() -> RegrasDdd.repositoriosSoDeRaizesDeAgregado().check(fixture))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("EntidadesSoltas guarda a entidade")
                .hasMessageContaining("não guarda nenhuma raiz de agregado");
    }
}
