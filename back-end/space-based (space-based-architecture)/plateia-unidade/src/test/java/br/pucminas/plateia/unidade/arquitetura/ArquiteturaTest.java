package br.pucminas.plateia.unidade.arquitetura;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** Section 12, rule 1 and T20: the unit has no repository and no connection to the database. */
@AnalyzeClasses(packages = "br.pucminas.plateia.unidade", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaTest {

    @ArchTest
    static final ArchRule unidadeNaoFalaComOBanco = noClasses()
            .should().dependOnClassesThat().resideInAnyPackage(
                    "java.sql..", "javax.sql..", "jakarta.persistence..", "org.springframework.jdbc..",
                    "org.springframework.data..", "org.postgresql..")
            .because("a unidade de processamento tira o banco do caminho da compra (seção 7.1)");

    @ArchTest
    static final ArchRule soAGradeConfiguraOHazelcast = noClasses()
            .that().resideOutsideOfPackages("..grade..", "..config..", "..api..")
            .should().dependOnClassesThat().haveFullyQualifiedName("com.hazelcast.core.HazelcastInstance")
            .because("os serviços falam com a grade pela fachada Grade");
}
