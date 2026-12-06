package br.pucminas.lastro.arquitetura;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** Section 10: a dependency that breaks the pipeline style fails the build. */
@AnalyzeClasses(packages = "br.pucminas.lastro", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaPipelineTest {

    /** Rule 1: the core is generic and knows nothing about bank statements or databases. */
    @ArchTest
    static final ArchRule nucleoNaoDependeDoProjeto = classes()
            .that().resideInAPackage(RegrasDeArquitetura.NUCLEO)
            .should().onlyDependOnClassesThat().resideInAnyPackage(RegrasDeArquitetura.NUCLEO, "java..");

    @ArchTest
    static final ArchRule filtroNaoDependeDeOutroFiltro = RegrasDeArquitetura.FILTRO_NAO_DEPENDE_DE_FILTRO;

    /** Rule 3: filters 1 to 6 are plain Java, testable without Spring and without a database. */
    @ArchTest
    static final ArchRule filtrosSaoJavaPuro = noClasses()
            .that().resideInAnyPackage(RegrasDeArquitetura.FILTROS, "br.pucminas.lastro.pipeline.mensagens..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework..", "jakarta.persistence..",
                    "br.pucminas.lastro.persistencia..", "br.pucminas.lastro.api..", "br.pucminas.lastro.aplicacao..");

    /** Rule 4: the REST shell goes through the application layer. */
    @ArchTest
    static final ArchRule apiPassaPelaAplicacao = noClasses()
            .that().resideInAPackage("br.pucminas.lastro.api..")
            .should().dependOnClassesThat().resideInAnyPackage("br.pucminas.lastro.persistencia..",
                    "br.pucminas.lastro.pipeline..");

    @ArchTest
    static final ArchRule dominioNaoDependeDeNenhumaOutraParte = noClasses()
            .that().resideInAPackage("br.pucminas.lastro.dominio..")
            .should().dependOnClassesThat().resideInAnyPackage("br.pucminas.lastro.api..",
                    "br.pucminas.lastro.aplicacao..", "br.pucminas.lastro.persistencia..", "br.pucminas.lastro.pipeline..");

    @ArchTest
    static final ArchRule persistenciaNaoConheceAsCamadasDeCima = noClasses()
            .that().resideInAPackage("br.pucminas.lastro.persistencia..")
            .should().dependOnClassesThat().resideInAnyPackage("br.pucminas.lastro.api..", "br.pucminas.lastro.aplicacao..");
}
