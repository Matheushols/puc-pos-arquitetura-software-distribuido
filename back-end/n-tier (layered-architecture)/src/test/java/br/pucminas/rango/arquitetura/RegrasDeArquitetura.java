package br.pucminas.rango.arquitetura;

import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

/** Packages are fully qualified: "..persistence.." alone would also match jakarta.persistence. */
final class RegrasDeArquitetura {

    static final ArchRule CAMADAS_FECHADAS = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .layer("Apresentacao").definedBy("br.pucminas.rango.presentation..")
            .layer("Negocio").definedBy("br.pucminas.rango.business..")
            .layer("Persistencia").definedBy("br.pucminas.rango.persistence..")
            .whereLayer("Apresentacao").mayNotBeAccessedByAnyLayer()
            .whereLayer("Negocio").mayOnlyBeAccessedByLayers("Apresentacao")
            .whereLayer("Persistencia").mayOnlyBeAccessedByLayers("Negocio");

    private RegrasDeArquitetura() {
    }
}
