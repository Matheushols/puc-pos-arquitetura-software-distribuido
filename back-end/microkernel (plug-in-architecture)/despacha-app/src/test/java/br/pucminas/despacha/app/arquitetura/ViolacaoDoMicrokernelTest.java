package br.pucminas.despacha.app.arquitetura;

import br.pucminas.despacha.nucleo.violacao.NucleoQueConheceUmPlugin;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Proves the rules are not empty: a core class that imports a plugin class is caught (T28). */
class ViolacaoDoMicrokernelTest {

    private final JavaClasses violacao = new ClassFileImporter().importClasses(NucleoQueConheceUmPlugin.class);

    @Test
    void nucleoQueImportaUmPluginQuebraORegraDeDependencia() {
        assertThat(RegrasDoMicrokernel.NUCLEO_NAO_CONHECE_PLUGINS.evaluate(violacao).hasViolation()).isTrue();
        assertThat(RegrasDoMicrokernel.NUCLEO_SO_CONHECE_O_CONTRATO.evaluate(violacao).hasViolation()).isTrue();
    }
}
