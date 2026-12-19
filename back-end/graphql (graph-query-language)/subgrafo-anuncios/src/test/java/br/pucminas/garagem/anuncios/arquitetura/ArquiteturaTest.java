package br.pucminas.garagem.anuncios.arquitetura;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;

import org.springframework.graphql.data.method.annotation.SchemaMapping;

import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

import br.pucminas.garagem.anuncios.dominio.Anuncio;

/** Section 16 (graphql → dominio ← persistencia) and section 9.3 (related fields only through a DataLoader). */
@AnalyzeClasses(packages = "br.pucminas.garagem", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaTest {

    @ArchTest
    static final ArchRule dominioSemGraphqlNemBanco = noClasses()
            .that().resideInAPackage("..anuncios.dominio..")
            .should().dependOnClassesThat().resideInAnyPackage("graphql..", "org.springframework.graphql..",
                    "org.springframework.jdbc..", "org.springframework.data..", "java.sql..",
                    "..anuncios.graphql..", "..anuncios.persistencia..", "..anuncios.outbox..");

    @ArchTest
    static final ArchRule graphqlNaoConhecePersistencia = noClasses()
            .that().resideInAPackage("..anuncios.graphql..")
            .should().dependOnClassesThat().resideInAnyPackage("..anuncios.persistencia..", "..anuncios.outbox..");

    @ArchTest
    static final ArchRule naoImportaOutroSubgrafo = noClasses()
            .that().resideInAPackage("br.pucminas.garagem.anuncios..")
            .should().dependOnClassesThat().resideInAnyPackage("br.pucminas.garagem.vendedores..",
                    "br.pucminas.garagem.precos..", "br.pucminas.garagem.interacoes..");

    /** A field of {@code Anuncio} that calls a repository directly would run once per ad: the N+1. */
    @ArchTest
    static final ArchRule campoDeAnuncioNaoConsultaUmPorUm = noMethods()
            .that().areAnnotatedWith(SchemaMapping.class).and().haveRawParameterTypes(primeiroParametro())
            .should(chamarRepositorio());

    private static com.tngtech.archunit.base.DescribedPredicate<java.util.List<com.tngtech.archunit.core.domain.JavaClass>>
            primeiroParametro() {
        return com.tngtech.archunit.base.DescribedPredicate.describe("um Anuncio na origem",
                parametros -> !parametros.isEmpty() && parametros.getFirst().isEquivalentTo(Anuncio.class));
    }

    private static ArchCondition<JavaMethod> chamarRepositorio() {
        return new ArchCondition<>("chamar um repositório sem DataLoader") {
            @Override
            public void check(JavaMethod metodo, ConditionEvents eventos) {
                metodo.getMethodCallsFromSelf().stream()
                        .filter(chamada -> chamada.getTargetOwner().isInterface()
                                && chamada.getTargetOwner().getPackageName().endsWith(".dominio"))
                        .forEach(chamada -> eventos.add(SimpleConditionEvent.satisfied(metodo,
                                chamada.getDescription())));
            }
        };
    }
}
