package br.pucminas.largada.cronometragem;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(packages = "br.pucminas.largada.cronometragem", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaTest {

    @ArchTest
    static final ArchRule regras_sem_framework_nem_banco = noClasses().that().resideInAPackage("..regras..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework..", "java.sql..", "..dados..");
}
