package br.pucminas.chave.arquitetura;

import br.pucminas.chave.ChaveApplication;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

/** T21, part one: the modules of the application respect their declared dependencies and have no cycles. */
class ModulosTest {

    private final ApplicationModules modulos = ApplicationModules.of(ChaveApplication.class);

    @Test
    void t21ModulosRespeitamAsDependenciasDeclaradas() {
        modulos.verify();
    }

    /** Writes the C4 component diagrams of the modules to target/spring-modulith-docs. */
    @Test
    void documentarOsModulos() {
        new Documenter(modulos).writeModulesAsPlantUml().writeIndividualModulesAsPlantUml();
    }
}
