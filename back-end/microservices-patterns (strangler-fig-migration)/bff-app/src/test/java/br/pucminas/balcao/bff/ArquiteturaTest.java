package br.pucminas.balcao.bff;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** Section 21.1: the boundaries that the folders promise. */
@AnalyzeClasses(packages = "br.pucminas.balcao", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaTest {

    /** The only classes of Balcão seen from here are the ones of this service (section 16). */
    @ArchTest
    static final ArchRule SO_OS_CONTRATOS_SAO_COMPARTILHADOS =
            classes().should().resideInAPackage("br.pucminas.balcao.bff..");

    /** Section 9.2: the BFF composes and owns no data. */
    @ArchTest
    static final ArchRule SEM_BANCO = noClasses()
            .should().dependOnClassesThat().resideInAnyPackage("java.sql..", "javax.sql..", "org.springframework.jdbc..");
}
