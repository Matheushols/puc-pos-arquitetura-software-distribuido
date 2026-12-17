package br.pucminas.rotaviva.ingestao.arquitetura;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** Section 14: the rules do not know the transport, and the services only share the contracts. */
@AnalyzeClasses(packages = "br.pucminas.rotaviva", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaTest {

    @ArchTest
    static final ArchRule regrasSemGrpcNemSpringNemBanco = noClasses()
            .that().resideInAPackage("..ingestao.regras..")
            .should().dependOnClassesThat().resideInAnyPackage("io.grpc..", "org.springframework..", "java.sql..");

    @ArchTest
    static final ArchRule naoImportaOutrosServicos = noClasses()
            .that().resideInAPackage("..ingestao..")
            .should().dependOnClassesThat().resideInAnyPackage("..monitoramento..", "..central..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule soOPacoteGrpcImplementaOContrato = noClasses()
            .that().resideOutsideOfPackage("..ingestao.grpc..")
            .and().resideInAPackage("..ingestao..")
            .should().dependOnClassesThat().haveSimpleNameEndingWith("ImplBase");
}
