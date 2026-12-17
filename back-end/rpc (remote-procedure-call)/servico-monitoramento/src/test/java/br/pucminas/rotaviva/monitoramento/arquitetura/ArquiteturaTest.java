package br.pucminas.rotaviva.monitoramento.arquitetura;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** Section 14: rules without transport or database, and no service imports another one. */
@AnalyzeClasses(packages = "br.pucminas.rotaviva", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaTest {

    @ArchTest
    static final ArchRule regrasPuras = noClasses()
            .that().resideInAPackage("..monitoramento.regras..")
            .should().dependOnClassesThat().resideInAnyPackage("io.grpc..", "org.springframework..", "java.sql..",
                    "br.pucminas.rotaviva.monitoramento.v1..", "br.pucminas.rotaviva.telemetria.v1..");

    @ArchTest
    static final ArchRule naoImportaOutrosServicos = noClasses()
            .that().resideInAPackage("br.pucminas.rotaviva.monitoramento..")
            .should().dependOnClassesThat().resideInAnyPackage("br.pucminas.rotaviva.ingestao..",
                    "br.pucminas.rotaviva.central..");

    @ArchTest
    static final ArchRule avaliacaoNaoConheceOTransporte = noClasses()
            .that().resideInAPackage("..monitoramento.avaliacao..")
            .should().dependOnClassesThat().resideInAPackage("io.grpc..");
}
