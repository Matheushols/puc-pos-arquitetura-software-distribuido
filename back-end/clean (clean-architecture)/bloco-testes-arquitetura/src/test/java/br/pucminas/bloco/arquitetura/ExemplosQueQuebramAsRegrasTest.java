package br.pucminas.bloco.arquitetura;

import br.pucminas.bloco.arquitetura.exemplos.adaptadores.entrada.rest.ControllerQueChamaJdbc;
import br.pucminas.bloco.arquitetura.exemplos.casosdeuso.fechamento.RespostaFechamento;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.EvaluationResult;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** T21 and T22: the rules are not empty promises; each one catches the mistake it was written for. */
class ExemplosQueQuebramAsRegrasTest {

    @Test
    void t21ControllerQueChamaORepositorioJdbcDireto() {
        EvaluationResult resultado = Regras.ENTRADA_NAO_CHAMA_SAIDA
                .evaluate(new ClassFileImporter().importClasses(ControllerQueChamaJdbc.class));

        assertThat(resultado.hasViolation()).isTrue();
        assertThat(resultado.getFailureReport().getDetails())
                .anyMatch(linha -> linha.contains("RepositorioCobrancasJdbc"));
    }

    @Test
    void t22RespostaFechamentoComUmaEntidade() {
        EvaluationResult resultado = Regras.MODELOS_SEM_ENTIDADES
                .evaluate(new ClassFileImporter().importClasses(RespostaFechamento.class));

        assertThat(resultado.hasViolation()).isTrue();
        assertThat(resultado.getFailureReport().getDetails())
                .anyMatch(linha -> linha.contains("expõe a entidade br.pucminas.bloco.entidades.Condominio"));
    }
}
