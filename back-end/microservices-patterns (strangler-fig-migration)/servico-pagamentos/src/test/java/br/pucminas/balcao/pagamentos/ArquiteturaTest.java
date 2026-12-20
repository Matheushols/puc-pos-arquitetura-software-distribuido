package br.pucminas.balcao.pagamentos;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

/** Section 21.1: the boundaries that the folders promise. */
@AnalyzeClasses(packages = "br.pucminas.balcao", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaTest {

    /** The only classes of Balcão seen from here are the ones of this service (section 16). */
    @ArchTest
    static final ArchRule SO_OS_CONTRATOS_SAO_COMPARTILHADOS =
            classes().should().resideInAPackage("br.pucminas.balcao.pagamentos..");

    @ArchTest
    static final ArchRule O_DOMINIO_NAO_CONHECE_INFRAESTRUTURA = classes().that().resideInAPackage("..dominio..")
            .should().onlyDependOnClassesThat().resideInAnyPackage("java..", "..dominio..");
}
