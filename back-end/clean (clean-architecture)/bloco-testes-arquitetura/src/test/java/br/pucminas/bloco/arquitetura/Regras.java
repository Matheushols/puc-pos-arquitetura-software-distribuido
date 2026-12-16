package br.pucminas.bloco.arquitetura;

import br.pucminas.bloco.entidades.Entidade;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.JavaMember;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.domain.JavaType;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

import java.util.stream.Stream;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Section 13.4: the dependency rule as code. Maven already keeps frameworks out of the inner circles' classpath;
 * these rules check what the compiler cannot see.
 */
final class Regras {

    static final String ENTIDADES = "br.pucminas.bloco.entidades..";
    static final String CASOS_DE_USO = "br.pucminas.bloco.casosdeuso..";
    static final String MODELOS = "..casosdeuso..";
    static final String ENTRADA = "..adaptadores.entrada..";
    static final String SAIDA = "..adaptadores.saida..";

    private Regras() {
    }

    static final ArchRule CIRCULOS_INTERNOS_SEM_FRAMEWORKS = noClasses()
            .that().resideInAnyPackage(ENTIDADES, CASOS_DE_USO)
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework..", "jakarta.persistence..",
                    "java.sql..", "com.fasterxml..")
            .as("Nenhuma classe em entidades ou casos-de-uso usa org.springframework, jakarta.persistence, "
                    + "java.sql ou com.fasterxml");

    static final ArchRule ENTIDADES_SO_DEPENDEM_DE_JAVA = classes()
            .that().resideInAPackage(ENTIDADES)
            .should().onlyDependOnClassesThat().resideInAnyPackage(ENTIDADES, "java..")
            .as("Entidades só dependem de si mesmas e do Java");

    static final ArchRule CASOS_DE_USO_SO_DEPENDEM_DAS_ENTIDADES = classes()
            .that().resideInAPackage(CASOS_DE_USO)
            .should().onlyDependOnClassesThat().resideInAnyPackage(CASOS_DE_USO, ENTIDADES, "java..")
            .as("Casos de uso só dependem das entidades e do Java");

    /** T21. */
    static final ArchRule ENTRADA_NAO_CHAMA_SAIDA = noClasses()
            .that().resideInAPackage(ENTRADA)
            .should().dependOnClassesThat().resideInAPackage(SAIDA)
            .as("Adaptadores de entrada não chamam adaptadores de saída");

    /** T22: request and response models carry identifiers and values, never an entity. */
    static final ArchRule MODELOS_SEM_ENTIDADES = classes()
            .that().resideInAPackage(MODELOS)
            .and().haveNameMatching(".*\\.(Resposta|Linha|Pedido)\\w*")
            .should(naoExporEntidades(false))
            .as("Modelos de pedido e de resposta não contêm entidades");

    static final ArchRule ADAPTADORES_DE_ENTRADA_SEM_ENTIDADES = classes()
            .that().resideInAPackage(ENTRADA)
            .should(naoExporEntidades(true))
            .as("Entidades não aparecem nas assinaturas públicas dos adaptadores de entrada");

    static final ArchRule TODA_PORTA_TEM_ADAPTADOR = classes()
            .that().resideInAPackage("br.pucminas.bloco.casosdeuso.portas..").and().areInterfaces()
            .should(terImplementacaoFora())
            .as("Toda porta de saída tem pelo menos um adaptador");

    private static final DescribedPredicate<JavaClass> ENTIDADE = DescribedPredicate.describe("entidade",
            c -> c.isAssignableTo(Entidade.class) && !c.isEquivalentTo(Entidade.class));

    private static ArchCondition<JavaClass> naoExporEntidades(boolean soAssinaturasPublicas) {
        return new ArchCondition<>("não expor entidades") {
            @Override
            public void check(JavaClass classe, ConditionEvents eventos) {
                Stream<JavaMember> membros = Stream.concat(classe.getFields().stream(),
                        Stream.concat(classe.getMethods().stream(), classe.getConstructors().stream()));
                membros.filter(m -> !soAssinaturasPublicas || m.getModifiers().contains(JavaModifier.PUBLIC))
                        .forEach(membro -> tipos(membro).filter(t -> t.getAllInvolvedRawTypes().stream()
                                        .anyMatch(ENTIDADE))
                                .forEach(t -> eventos.add(SimpleConditionEvent.violated(membro,
                                        membro.getFullName() + " expõe a entidade " + t.getName()))));
            }
        };
    }

    private static Stream<JavaType> tipos(JavaMember membro) {
        if (membro instanceof JavaField campo) return Stream.of(campo.getType());
        Stream<JavaType> parametros = membro instanceof com.tngtech.archunit.core.domain.JavaCodeUnit unidade
                ? unidade.getParameterTypes().stream().map(JavaType.class::cast) : Stream.empty();
        return membro instanceof JavaMethod metodo ? Stream.concat(parametros, Stream.of(metodo.getReturnType()))
                : parametros;
    }

    private static ArchCondition<JavaClass> terImplementacaoFora() {
        return new ArchCondition<>("ter implementação nos adaptadores ou no componente principal") {
            @Override
            public void check(JavaClass porta, ConditionEvents eventos) {
                boolean implementada = porta.getAllSubclasses().stream()
                        .anyMatch(c -> c.getPackageName().startsWith("br.pucminas.bloco.adaptadores")
                                || c.getPackageName().startsWith("br.pucminas.bloco.aplicacao"));
                if (!implementada) {
                    eventos.add(SimpleConditionEvent.violated(porta, porta.getName() + " não tem adaptador"));
                }
            }
        };
    }
}
