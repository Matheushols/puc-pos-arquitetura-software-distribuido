package br.pucminas.aval.testes;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RegrasDosServicosTest {

    @Test
    void t22ServicoCorporativoChamandoOutroQuebraARegra() {
        JavaClasses credito = new ClassFileImporter().importPackages("br.pucminas.aval.credito.exemplo");
        assertThatThrownBy(() -> RegrasDosServicos.naoChamaOutroServico().check(credito))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("ChamaContratosDireto");
    }
}
