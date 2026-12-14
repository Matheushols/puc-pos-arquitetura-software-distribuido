package br.pucminas.chave.arquitetura;

import br.pucminas.chave.ChaveApplication;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.core.Violations;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** T21, part two: a class of Financeiro that imports the domain of Locação breaks the build. */
class ModulosComViolacaoTest {

    private static final ImportOption TUDO_INCLUSIVE_TESTES = local -> true;

    @Test
    void t21ImportarODominioDeOutroModuloEhViolacao() {
        ApplicationModules comFixture = ApplicationModules.of(ChaveApplication.class, TUDO_INCLUSIVE_TESTES);

        assertThatThrownBy(comFixture::verify)
                .isInstanceOf(Violations.class)
                .hasMessageContaining("FinanceiroLendoContratoDaLocacao")
                .hasMessageContaining("locacao");
    }
}
