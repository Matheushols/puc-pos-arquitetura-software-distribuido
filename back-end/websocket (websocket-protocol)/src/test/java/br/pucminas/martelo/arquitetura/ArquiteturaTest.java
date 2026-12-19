package br.pucminas.martelo.arquitetura;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** Section 14: adapters → aplicacao → dominio. */
@AnalyzeClasses(packages = "br.pucminas.martelo", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaTest {

    @ArchTest
    static final ArchRule dominioSoConheceOJava = noClasses().that().resideInAPackage("..martelo.dominio..")
            .should().dependOnClassesThat().resideOutsideOfPackages("java..", "..martelo.dominio..");

    @ArchTest
    static final ArchRule aplicacaoSoConheceAsPortas = noClasses().that().resideInAPackage("..martelo.aplicacao..")
            .should().dependOnClassesThat().resideInAnyPackage("..martelo.persistencia..", "..martelo.tempo_real..",
                    "..martelo.api..", "..martelo.seguranca..", "org.springframework.jdbc..",
                    "org.springframework.web..", "org.springframework.data..");

    @ArchTest
    static final ArchRule adaptadoresDeEntradaNaoConhecemOBanco = noClasses()
            .that().resideInAnyPackage("..martelo.tempo_real..", "..martelo.api..")
            .should().dependOnClassesThat().resideInAnyPackage("..martelo.persistencia..",
                    "org.springframework.jdbc..");

    @ArchTest
    static final ArchRule restEWebSocketSaoIndependentes = noClasses().that().resideInAPackage("..martelo.api..")
            .should().dependOnClassesThat().resideInAPackage("..martelo.tempo_real..");
}
