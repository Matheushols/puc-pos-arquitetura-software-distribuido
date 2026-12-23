package br.coop.sol.arquitetura;

import br.coop.sol.SolApplication;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.core.Violations;
import org.springframework.modulith.docs.Documenter;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** ADR-SOL-01: modules only talk through their public types and events, without cycles. */
class ModulosTest {

    private final ApplicationModules modulos = ApplicationModules.of(SolApplication.class);

    @Test
    void modulosRespeitamAsDependenciasDeclaradas() {
        modulos.verify();
    }

    /** T11: with the test classes included, a class of Rateio that uses a repository of Compensação is refused. */
    @Test
    void t11RepositorioDeOutroModuloEhViolacao() {
        ApplicationModules comViolacao = ApplicationModules.of(SolApplication.class, local -> true);

        assertThatThrownBy(comViolacao::verify)
                .isInstanceOf(Violations.class)
                .hasMessageContaining("RateioLendoCompensacao");
    }

    /** Writes the C4 component diagrams of the modules to target/spring-modulith-docs. */
    @Test
    void documentarOsModulos() {
        new Documenter(modulos).writeModulesAsPlantUml().writeIndividualModulesAsPlantUml();
    }
}
