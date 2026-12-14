package br.pucminas.chave.arquitetura;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaParameterizedType;
import com.tngtech.archunit.core.domain.JavaType;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Entity;
import org.jmolecules.ddd.annotation.Repository;

import java.util.HashSet;
import java.util.Set;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

/** Rules that jMolecules does not ship and this project needs. */
final class RegrasDdd {

    private RegrasDdd() {
    }

    /** T22: a repository loads and saves aggregate roots only, never an entity inside an aggregate. */
    static ArchRule repositoriosSoDeRaizesDeAgregado() {
        return classes().that().areAnnotatedWith(Repository.class).and().areInterfaces()
                .should(guardarSoRaizesDeAgregado())
                .because("só a raiz do agregado tem repositório (RN de DDD, seção 10)");
    }

    private static ArchCondition<JavaClass> guardarSoRaizesDeAgregado() {
        return new ArchCondition<>("guardar só raízes de agregado") {
            @Override
            public void check(JavaClass repositorio, ConditionEvents eventos) {
                Set<JavaClass> tipos = new HashSet<>();
                for (JavaMethod metodo : repositorio.getMethods()) {
                    metodo.getParameterTypes().forEach(t -> coletar(t, tipos));
                    coletar(metodo.getReturnType(), tipos);
                }
                boolean temRaiz = tipos.stream().anyMatch(ehRaiz::test);
                tipos.stream().filter(ehEntidadeInterna::test).forEach(entidade -> eventos.add(
                        SimpleConditionEvent.violated(repositorio, repositorio.getName()
                                + " guarda a entidade " + entidade.getName() + ", que não é raiz de agregado")));
                if (!temRaiz) {
                    eventos.add(SimpleConditionEvent.violated(repositorio,
                            repositorio.getName() + " não guarda nenhuma raiz de agregado"));
                }
            }
        };
    }

    private static void coletar(JavaType tipo, Set<JavaClass> tipos) {
        tipos.add(tipo.toErasure());
        if (tipo instanceof JavaParameterizedType parametrizado) {
            parametrizado.getActualTypeArguments().forEach(argumento -> coletar(argumento, tipos));
        }
    }

    private static final DescribedPredicate<JavaClass> ehRaiz =
            DescribedPredicate.describe("raiz de agregado", c -> c.isAnnotatedWith(AggregateRoot.class));

    private static final DescribedPredicate<JavaClass> ehEntidadeInterna =
            DescribedPredicate.describe("entidade interna", c -> c.isAnnotatedWith(Entity.class));
}
