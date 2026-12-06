package br.pucminas.despacha.app.arquitetura;

import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/** Dependency rules of section 8.1, shared by the architecture test and by the test that proves they bite. */
final class RegrasDoMicrokernel {

    static final String SPI = "br.pucminas.despacha.spi..";
    static final String NUCLEO = "br.pucminas.despacha.nucleo..";
    static final String APP = "br.pucminas.despacha.app..";
    static final String PLUGINS = "br.pucminas.despacha.plugins..";

    /** Rule 3 (T28): the core never names a carrier. */
    static final ArchRule NUCLEO_NAO_CONHECE_PLUGINS = noClasses()
            .that().resideInAPackage(NUCLEO)
            .should().dependOnClassesThat().resideInAPackage(PLUGINS);

    /** Rule 3: the core is plain Java and only knows the contract. */
    static final ArchRule NUCLEO_SO_CONHECE_O_CONTRATO = classes()
            .that().resideInAPackage(NUCLEO)
            .should().onlyDependOnClassesThat().resideInAnyPackage(NUCLEO, SPI, "java..");

    /** Rule 1: the contract depends on nothing of the project. */
    static final ArchRule SPI_ISOLADO = noClasses()
            .that().resideInAPackage(SPI)
            .should().dependOnClassesThat().resideInAnyPackage(NUCLEO, APP, PLUGINS, "org.springframework..");

    /** Rule 2: a plugin sees the contract and its own package only. */
    static final ArchRule PLUGINS_SO_CONHECEM_O_CONTRATO = classes()
            .that().resideInAPackage(PLUGINS)
            .should().onlyDependOnClassesThat().resideInAnyPackage(SPI, PLUGINS, "java..");

    static final ArchRule PLUGINS_NAO_SE_CONHECEM = slices()
            .matching("br.pucminas.despacha.plugins.(*)..")
            .should().notDependOnEachOther();

    /** Rule 4: even the app reaches plugins only through the registry, never by class. */
    static final ArchRule APP_NAO_CONHECE_PLUGINS = noClasses()
            .that().resideInAPackage(APP)
            .should().dependOnClassesThat().resideInAPackage(PLUGINS);

    private RegrasDoMicrokernel() {
    }
}
