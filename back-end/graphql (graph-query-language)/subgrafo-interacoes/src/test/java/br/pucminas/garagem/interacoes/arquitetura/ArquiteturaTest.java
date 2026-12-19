package br.pucminas.garagem.interacoes.arquitetura;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** Section 16: graphql → dominio ← persistencia, and no subgraph imports another one. */
@AnalyzeClasses(packages = "br.pucminas.garagem", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaTest {

    @ArchTest
    static final ArchRule dominioSemGraphqlNemBanco = noClasses()
            .that().resideInAPackage("..interacoes.dominio..")
            .should().dependOnClassesThat().resideInAnyPackage("graphql..", "org.springframework.graphql..",
                    "org.springframework.jdbc..", "org.springframework.data..", "java.sql..",
                    "..interacoes.graphql..", "..interacoes.persistencia..", "..interacoes.eventos..");

    @ArchTest
    static final ArchRule graphqlNaoConhecePersistencia = noClasses()
            .that().resideInAPackage("..interacoes.graphql..")
            .should().dependOnClassesThat().resideInAPackage("..interacoes.persistencia..");

    @ArchTest
    static final ArchRule naoImportaOutroSubgrafo = noClasses()
            .that().resideInAPackage("br.pucminas.garagem.interacoes..")
            .should().dependOnClassesThat().resideInAnyPackage("br.pucminas.garagem.anuncios..",
                    "br.pucminas.garagem.vendedores..", "br.pucminas.garagem.precos..");
}
