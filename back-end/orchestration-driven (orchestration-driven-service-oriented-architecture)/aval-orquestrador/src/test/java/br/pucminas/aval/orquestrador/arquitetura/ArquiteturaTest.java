package br.pucminas.aval.orquestrador.arquitetura;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ArquiteturaTest {

    private static final JavaClasses FLUXO = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("br.pucminas.aval.orquestrador.fluxo");

    @Test
    void fluxoDeterministico() {
        RegrasDoFluxo.deterministico().check(FLUXO);
    }

    @Test
    void fluxoSemRegraDeCredito() {
        RegrasDoFluxo.semRegraDeCredito().check(FLUXO);
    }

    @Test
    void t21FluxoComLocalDateNowQuebraARegra() {
        JavaClasses exemplo = new ClassFileImporter().importPackages("br.pucminas.aval.orquestrador.fluxo.exemplo");
        assertThatThrownBy(() -> RegrasDoFluxo.deterministico().check(exemplo))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("LocalDate.now()");
    }
}
