package br.coop.sol.assistente.perguntas;

import br.coop.sol.assistente.DocumentosDoRepositorio;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class PerguntasTest {

    /** A03 is the second line: only five passages were sent. */
    @ParameterizedTest
    @CsvSource({"Monólito modular [1]., true", "Monólito modular [7]., false", "Um [1] e outro [7]., false",
            "'Dois juntos [1, 3].', true", "'Junto com um falso [1, 9].', false", "Sem citação nenhuma., false",
            "Zero não existe [0]., false", "Nem isto [a]., false"})
    void a03SoValeRespostaComTodasAsCitacoesEnviadas(String resposta, boolean valida) {
        assertThat(Citacoes.validas(resposta, 5)).isEqualTo(valida);
    }

    @ParameterizedTest
    @CsvSource({"O que cita a RN06?, RN06", "A rn06 mudou. O que muda?, RN06", "Quais casos dependem da ADR-SOL-03?, ADR-SOL-03",
            "O que diz a RN06?, ''", "O que cita a RN06 e a RN07?, ''", "Por que não usamos Kafka?, ''"})
    void perguntaDeImpactoNaoPrecisaDeIa(String pergunta, String codigo) {
        assertThat(Impacto.codigoDaPergunta(pergunta).orElse("")).isEqualTo(codigo);
    }

    /** A07. */
    @Test
    void a07RN06EhCitadaPorTresCasosDeUsoEUmaAdr() {
        Impacto impacto = new Impacto(DocumentosDoRepositorio.PASTA);

        assertThat(impacto.de("rn06").citantes()).extracting(Impacto.Citante::arquivo).containsExactly(
                "docs/adr/adr-sol-05.md", "docs/casos-de-uso/uc05.md", "docs/casos-de-uso/uc06.md",
                "docs/casos-de-uso/uc07.md");
    }
}
