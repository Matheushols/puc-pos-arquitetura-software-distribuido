package br.pucminas.bloco.arquitetura;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The rules of section 13.4 on the production code of every module. */
class RegraDeDependenciaTest {

    private static JavaClasses sistema;

    @BeforeAll
    static void importar() {
        sistema = new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("br.pucminas.bloco");
    }

    @Test
    void circulosInternosSemFrameworks() {
        Regras.CIRCULOS_INTERNOS_SEM_FRAMEWORKS.check(sistema);
    }

    @Test
    void entidadesSoDependemDeJava() {
        Regras.ENTIDADES_SO_DEPENDEM_DE_JAVA.check(sistema);
    }

    @Test
    void casosDeUsoSoDependemDasEntidades() {
        Regras.CASOS_DE_USO_SO_DEPENDEM_DAS_ENTIDADES.check(sistema);
    }

    @Test
    void entradaNaoChamaSaida() {
        Regras.ENTRADA_NAO_CHAMA_SAIDA.check(sistema);
    }

    @Test
    void modelosSemEntidades() {
        Regras.MODELOS_SEM_ENTIDADES.check(sistema);
    }

    @Test
    void adaptadoresDeEntradaSemEntidades() {
        Regras.ADAPTADORES_DE_ENTRADA_SEM_ENTIDADES.check(sistema);
    }

    @Test
    void todaPortaTemAdaptador() {
        Regras.TODA_PORTA_TEM_ADAPTADOR.check(sistema);
    }
}
