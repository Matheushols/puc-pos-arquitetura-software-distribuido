package br.pucminas.rango.arquitetura;

import br.pucminas.rango.presentation.ControllerQueAcessaRepositorio;
import br.pucminas.rango.persistence.ClienteRepository;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.EvaluationResult;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ViolacaoDeCamadaTest {

    @Test
    void controllerQueImportaRepositorioQuebraARegraDasCamadas() { // T23
        JavaClasses classes = new ClassFileImporter()
                .importClasses(ControllerQueAcessaRepositorio.class, ClienteRepository.class);

        EvaluationResult resultado = RegrasDeArquitetura.CAMADAS_FECHADAS.evaluate(classes);

        assertThat(resultado.hasViolation()).isTrue();
        assertThat(resultado.getFailureReport().getDetails())
                .anyMatch(detalhe -> detalhe.contains("ControllerQueAcessaRepositorio")
                        && detalhe.contains("ClienteRepository"));
    }
}
