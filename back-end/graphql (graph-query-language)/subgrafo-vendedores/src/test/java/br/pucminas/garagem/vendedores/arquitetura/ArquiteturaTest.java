package br.pucminas.garagem.vendedores.arquitetura;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** Section 16: graphql → dominio ← persistencia, and no subgraph imports another one. */
@AnalyzeClasses(packages = "br.pucminas.garagem", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaTest {

    @ArchTest
    static final ArchRule dominioPuro = noClasses()
            .that().resideInAPackage("..vendedores.dominio..")
            .should().dependOnClassesThat().resideInAnyPackage("graphql..", "org.springframework..", "java.sql..",
                    "..vendedores.graphql..", "..vendedores.persistencia..");

    @ArchTest
    static final ArchRule graphqlNaoConhecePersistencia = noClasses()
            .that().resideInAPackage("..vendedores.graphql..")
            .should().dependOnClassesThat().resideInAPackage("..vendedores.persistencia..");

    @ArchTest
    static final ArchRule naoImportaOutroSubgrafo = noClasses()
            .that().resideInAPackage("br.pucminas.garagem.vendedores..")
            .should().dependOnClassesThat().resideInAnyPackage("br.pucminas.garagem.anuncios..",
                    "br.pucminas.garagem.precos..", "br.pucminas.garagem.interacoes..");
}
