package br.pucminas.pulso.matriculas.negocio;

import br.pucminas.pulso.matriculas.dominio.Abrangencia;
import br.pucminas.pulso.matriculas.dominio.FaixaHorario;
import br.pucminas.pulso.matriculas.dominio.Matricula;
import br.pucminas.pulso.matriculas.dominio.Plano;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CalculadoraMultaCancelamentoTest {

    private static final Plano TRIMESTRAL = new Plano("Trimestral Rede", new BigDecimal("119.90"), 3,
            Abrangencia.REDE, FaixaHorario.LIVRE, Set.of(1L));
    private static final Plano MENSAL = new Plano("Mensal Unidade", new BigDecimal("129.90"), 0,
            Abrangencia.UNIDADE, FaixaHorario.LIVRE, Set.of(1L));
    private static final LocalDate INICIO = LocalDate.of(2026, 11, 10);

    @Test
    @DisplayName("T06: cancelar o Trimestral depois de 1 paga custa 47,96")
    void t06TrimestralDepoisDaPrimeira() {
        SimulacaoCancelamento simulacao = CalculadoraMultaCancelamento.simular(ativa(TRIMESTRAL), List.of(),
                INICIO.plusDays(1));

        assertThat(simulacao.dentroDaFidelidade()).isTrue();
        assertThat(simulacao.mensalidadesRestantes()).isEqualTo(2);
        assertThat(simulacao.valorRestante()).isEqualByComparingTo("239.80");
        assertThat(simulacao.multa()).isEqualByComparingTo("47.96");
    }

    @Test
    @DisplayName("T07: cancelar o Mensal Unidade não tem multa")
    void t07SemFidelidade() {
        SimulacaoCancelamento simulacao = CalculadoraMultaCancelamento.simular(ativa(MENSAL), List.of(),
                INICIO.plusDays(1));

        assertThat(simulacao.dentroDaFidelidade()).isFalse();
        assertThat(simulacao.multa()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("RN05: mensalidade vencida e não paga não entra na multa, porque continua devida")
    void vencidaNaoEntraNaMulta() {
        SimulacaoCancelamento simulacao = CalculadoraMultaCancelamento.simular(ativa(TRIMESTRAL), List.of(),
                LocalDate.of(2026, 12, 18));

        assertThat(simulacao.mensalidadesRestantes()).isEqualTo(1);
        assertThat(simulacao.multa()).isEqualByComparingTo("23.98");
    }

    @Test
    @DisplayName("RN05: depois do fim da fidelidade não há multa")
    void foraDaFidelidade() {
        SimulacaoCancelamento simulacao = CalculadoraMultaCancelamento.simular(ativa(TRIMESTRAL), List.of(),
                LocalDate.of(2027, 2, 10));

        assertThat(simulacao.multa()).isEqualByComparingTo("0.00");
    }

    private static Matricula ativa(Plano plano) {
        Matricula matricula = Matricula.nova(2210L, plano, 1L, INICIO);
        matricula.ativar();
        return matricula;
    }
}
