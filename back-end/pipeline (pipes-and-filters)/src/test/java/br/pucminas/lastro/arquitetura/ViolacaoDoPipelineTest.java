package br.pucminas.lastro.arquitetura;

import br.pucminas.lastro.pipeline.filtros.Deduplicador;
import br.pucminas.lastro.pipeline.filtros.ValidadorQueChamaODeduplicador;
import br.pucminas.lastro.pipeline.mensagens.LancamentoNormalizado;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.EvaluationResult;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ViolacaoDoPipelineTest {

    @Test
    void filtroQueImportaOutroFiltroQuebraARegra() { // T26
        JavaClasses classes = new ClassFileImporter()
                .importClasses(ValidadorQueChamaODeduplicador.class, Deduplicador.class, LancamentoNormalizado.class);

        EvaluationResult resultado = RegrasDeArquitetura.FILTRO_NAO_DEPENDE_DE_FILTRO.evaluate(classes);

        assertThat(resultado.hasViolation()).isTrue();
        assertThat(resultado.getFailureReport().getDetails())
                .anyMatch(detalhe -> detalhe.contains("ValidadorQueChamaODeduplicador") && detalhe.contains("Deduplicador"));
    }

    @Test
    void filtroQueSoUsaMensagensRespeitaARegra() {
        JavaClasses classes = new ClassFileImporter()
                .importClasses(Deduplicador.class, LancamentoNormalizado.class);

        assertThat(RegrasDeArquitetura.FILTRO_NAO_DEPENDE_DE_FILTRO.evaluate(classes).hasViolation()).isFalse();
    }
}
