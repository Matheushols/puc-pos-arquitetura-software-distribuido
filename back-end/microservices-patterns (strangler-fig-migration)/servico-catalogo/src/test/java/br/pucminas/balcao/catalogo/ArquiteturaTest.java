package br.pucminas.balcao.catalogo;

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
            classes().should().resideInAPackage("br.pucminas.balcao.catalogo..");

    /** Section 7.2: the old names stop at the anticorruption layer. */
    @ArchTest
    static final ArchRule O_LEGADO_NAO_VAZA = noClasses().that().resideOutsideOfPackage("..legado..")
            .should().dependOnClassesThat().resideInAPackage("..legado..");
}
