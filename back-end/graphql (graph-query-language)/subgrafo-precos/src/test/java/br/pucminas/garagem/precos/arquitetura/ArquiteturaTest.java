package br.pucminas.garagem.precos.arquitetura;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** Section 16: prices and loans do not know GraphQL, and no subgraph imports another one. */
@AnalyzeClasses(packages = "br.pucminas.garagem", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaTest {

    @ArchTest
    static final ArchRule regrasSemGraphql = noClasses()
            .that().resideInAnyPackage("..precos.fipe..", "..precos.financiamento..")
            .should().dependOnClassesThat().resideInAnyPackage("graphql..", "org.springframework.graphql..",
                    "..precos.graphql..");

    @ArchTest
    static final ArchRule naoImportaOutroSubgrafo = noClasses()
            .that().resideInAPackage("br.pucminas.garagem.precos..")
            .should().dependOnClassesThat().resideInAnyPackage("br.pucminas.garagem.anuncios..",
                    "br.pucminas.garagem.vendedores..", "br.pucminas.garagem.interacoes..");
}
