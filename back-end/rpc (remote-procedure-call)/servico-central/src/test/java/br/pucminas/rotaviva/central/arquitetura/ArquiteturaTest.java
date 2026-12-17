package br.pucminas.rotaviva.central.arquitetura;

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
            .that().resideInAPackage("..central.regras..")
            .should().dependOnClassesThat().resideInAnyPackage("io.grpc..", "org.springframework..", "java.sql..",
                    "br.pucminas.rotaviva.central.v1..");

    @ArchTest
    static final ArchRule naoImportaOutrosServicos = noClasses()
            .that().resideInAPackage("br.pucminas.rotaviva.central..")
            .should().dependOnClassesThat().resideInAnyPackage("br.pucminas.rotaviva.ingestao..",
                    "br.pucminas.rotaviva.monitoramento.grpc..", "br.pucminas.rotaviva.monitoramento.avaliacao..");

    @ArchTest
    static final ArchRule canalNaoConheceOClienteDoMonitoramento = noClasses()
            .that().resideInAPackage("..central.canal..")
            .should().dependOnClassesThat().resideInAPackage("br.pucminas.rotaviva.monitoramento..");
}
