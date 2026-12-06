package br.pucminas.lastro.arquitetura;

import br.pucminas.lastro.pipeline.nucleo.Consumidor;
import br.pucminas.lastro.pipeline.nucleo.Filtro;
import br.pucminas.lastro.pipeline.nucleo.Produtor;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.assignableTo;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** Section 10. Packages are fully qualified: "..persistencia.." alone would also match other libraries. */
final class RegrasDeArquitetura {

    static final String NUCLEO = "br.pucminas.lastro.pipeline.nucleo..";
    static final String FILTROS = "br.pucminas.lastro.pipeline.filtros..";

    /** A concrete stage of the pipeline: something that implements Filtro, Produtor or Consumidor. */
    static final DescribedPredicate<JavaClass> ETAPA = DescribedPredicate.describe("uma etapa do pipeline",
            (JavaClass classe) -> !classe.isInterface()
                    && (assignableTo(Filtro.class).test(classe) || assignableTo(Produtor.class).test(classe)
                    || assignableTo(Consumidor.class).test(classe)));

    private static final DescribedPredicate<JavaClass> ETAPA_EM_FILTROS = DescribedPredicate.describe(
            "uma etapa do pacote de filtros", (JavaClass classe) -> classe.getPackageName().startsWith(
                    "br.pucminas.lastro.pipeline.filtros") && ETAPA.test(classe));

    /** Rule 2: filters only know each other through the messages that flow in the pipes. */
    static final ArchRule FILTRO_NAO_DEPENDE_DE_FILTRO = noClasses()
            .that(ETAPA_EM_FILTROS)
            .should().dependOnClassesThat(ETAPA_EM_FILTROS)
            .because("um filtro só conhece os outros pelas mensagens");

    private RegrasDeArquitetura() {
    }
}
