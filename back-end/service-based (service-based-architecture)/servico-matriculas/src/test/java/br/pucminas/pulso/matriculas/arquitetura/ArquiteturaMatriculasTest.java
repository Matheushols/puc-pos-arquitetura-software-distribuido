package br.pucminas.pulso.matriculas.arquitetura;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

/** Section 7.3: inside, each service is a small layered monolith. */
@AnalyzeClasses(packages = "br.pucminas.pulso.matriculas", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaMatriculasTest {

    @ArchTest
    static final ArchRule camadas = layeredArchitecture().consideringOnlyDependenciesInLayers()
            .layer("API").definedBy("..api..")
            .layer("Agendamento").definedBy("..agendamento..")
            .layer("Negocio").definedBy("..negocio..")
            .layer("Persistencia").definedBy("..persistencia..")
            .layer("Dominio").definedBy("..dominio..")
            .whereLayer("API").mayNotBeAccessedByAnyLayer()
            .whereLayer("Agendamento").mayNotBeAccessedByAnyLayer()
            .whereLayer("Negocio").mayOnlyBeAccessedByLayers("API", "Agendamento")
            .whereLayer("Persistencia").mayOnlyBeAccessedByLayers("Negocio")
            .whereLayer("Dominio").mayOnlyBeAccessedByLayers("API", "Agendamento", "Negocio", "Persistencia");
}
