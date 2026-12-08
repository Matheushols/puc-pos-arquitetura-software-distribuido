package br.pucminas.pulso.matriculas.negocio;

import br.pucminas.pulso.matriculas.dominio.Abrangencia;
import br.pucminas.pulso.matriculas.dominio.FaixaHorario;
import br.pucminas.pulso.matriculas.dominio.Matricula;
import br.pucminas.pulso.matriculas.dominio.Periodo;
import br.pucminas.pulso.matriculas.dominio.Plano;
import br.pucminas.pulso.matriculas.negocio.erros.CongelamentoNaoPermitidoException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RegrasDeCongelamentoTest {

    private static final LocalDate HOJE = LocalDate.of(2027, 3, 1);
    private static final Plano ANUAL = new Plano("Anual Rede", new BigDecimal("99.90"), 12, Abrangencia.REDE,
            FaixaHorario.LIVRE, Set.of(1L));

    private final Matricula matricula = ativa();

    @Test
    @DisplayName("T03: congelar 6 dias é recusado (mínimo 7)")
    void t03MinimoDeSeteDias() {
        assertThatThrownBy(() -> validar(List.of(), periodo(HOJE, 6)))
                .isInstanceOf(CongelamentoNaoPermitidoException.class)
                .hasMessageContaining("mínimo é de 7 dias");
    }

    @Test
    @DisplayName("T04: 20 dias e depois mais 15 no mesmo ano: o segundo é recusado (máximo 30)")
    void t04MaximoDeTrintaDiasPorAno() {
        List<Periodo> anteriores = List.of(periodo(HOJE, 20));

        assertThatThrownBy(() -> validar(anteriores, periodo(HOJE.plusMonths(2), 15)))
                .isInstanceOf(CongelamentoNaoPermitidoException.class)
                .hasMessageContaining("restam 10 dias");
        assertThatCode(() -> validar(anteriores, periodo(HOJE.plusMonths(2), 10))).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("RN04: o saldo de 30 dias volta no ano seguinte da matrícula")
    void saldoRenovaNoAnoSeguinteDaMatricula() {
        List<Periodo> anteriores = List.of(periodo(HOJE, 30));

        assertThatCode(() -> validar(anteriores, periodo(LocalDate.of(2027, 11, 10), 10))).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("RN04: só matrícula em dia pode congelar")
    void soEmDia() {
        assertThatThrownBy(() -> RegrasDeCongelamento.validar(matricula, List.of(), periodo(HOJE, 10), HOJE, false))
                .isInstanceOf(CongelamentoNaoPermitidoException.class)
                .hasMessageContaining("atraso");
    }

    @Test
    @DisplayName("Congelamentos não se sobrepõem nem começam no passado")
    void semSobreposicaoNemPassado() {
        assertThatThrownBy(() -> validar(List.of(periodo(HOJE, 10)), periodo(HOJE.plusDays(5), 10)))
                .hasMessageContaining("sobrepõe");
        assertThatThrownBy(() -> validar(List.of(), periodo(HOJE.minusDays(1), 10)))
                .hasMessageContaining("passado");
    }

    private void validar(List<Periodo> anteriores, Periodo novo) {
        RegrasDeCongelamento.validar(matricula, anteriores, novo, HOJE, true);
    }

    private static Periodo periodo(LocalDate inicio, int dias) {
        return new Periodo(inicio, inicio.plusDays(dias - 1L));
    }

    private static Matricula ativa() {
        Matricula matricula = Matricula.nova(1L, ANUAL, 1L, LocalDate.of(2026, 11, 10));
        matricula.ativar();
        return matricula;
    }
}
