package br.pucminas.hospeda.arquitetura;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

/**
 * Section 15: the REST layer on top, business below it, persistence and webhooks underneath, and a domain that
 * knows neither HTTP nor Spring nor the database.
 */
@AnalyzeClasses(packages = "br.pucminas.hospeda", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaTest {

    @ArchTest
    static final ArchRule camadas = layeredArchitecture().consideringOnlyDependenciesInLayers()
            .layer("API").definedBy("..api..")
            .layer("Negócio").definedBy("..negocio..")
            .layer("Webhooks").definedBy("..webhooks..")
            .layer("Persistência").definedBy("..persistencia..")
            .layer("Domínio").definedBy("..dominio..")
            .layer("Plataforma").definedBy("..plataforma..")
            .whereLayer("API").mayNotBeAccessedByAnyLayer()
            .whereLayer("Negócio").mayOnlyBeAccessedByLayers("API", "Plataforma")
            .whereLayer("Webhooks").mayOnlyBeAccessedByLayers("API", "Negócio", "Plataforma")
            .whereLayer("Persistência").mayOnlyBeAccessedByLayers("API", "Negócio", "Webhooks");

    @ArchTest
    static final ArchRule dominioSemFramework = noClasses().that().resideInAPackage("..dominio..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework..", "jakarta..",
                    "com.fasterxml..", "java.sql..", "..api..", "..negocio..", "..persistencia..", "..webhooks..");

    @ArchTest
    static final ArchRule negocioSemHttp = noClasses().that().resideInAPackage("..negocio..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework.web..", "jakarta.servlet..",
                    "org.springframework.http..");

    @ArchTest
    static final ArchRule sqlSoNaPersistenciaENosWebhooks = noClasses()
            .that().resideOutsideOfPackages("..persistencia..", "..webhooks..")
            .should().dependOnClassesThat().haveFullyQualifiedName("org.springframework.jdbc.core.simple.JdbcClient");
}
