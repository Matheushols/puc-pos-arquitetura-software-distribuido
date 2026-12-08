package br.pucminas.pulso.matriculas.negocio;

import br.pucminas.pulso.matriculas.dominio.Matricula;
import br.pucminas.pulso.matriculas.dominio.Periodo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;

/**
 * RN05: leaving within the loyalty period costs 20% of the monthly fees still missing to complete it.
 * Fees already due are not "missing": paid or not, they stay owed to Financeiro.
 */
public final class CalculadoraMultaCancelamento {

    private static final BigDecimal PERCENTUAL_MULTA = new BigDecimal("0.20");

    private CalculadoraMultaCancelamento() {
    }

    public static SimulacaoCancelamento simular(Matricula matricula, List<Periodo> congelamentos, LocalDate hoje) {
        if (!matricula.dentroDaFidelidade(hoje)) {
            return new SimulacaoCancelamento(false, 0, dinheiro(BigDecimal.ZERO), dinheiro(BigDecimal.ZERO));
        }
        int meses = matricula.getPlano().getMesesFidelidade();
        int restantes = meses - mensalidadesJaVencidas(matricula, congelamentos, hoje, meses);
        BigDecimal valorRestante = matricula.getPlano().getValorMensal().multiply(BigDecimal.valueOf(restantes));
        return new SimulacaoCancelamento(true, restantes, dinheiro(valorRestante),
                dinheiro(valorRestante.multiply(PERCENTUAL_MULTA)));
    }

    private static int mensalidadesJaVencidas(Matricula matricula, List<Periodo> congelamentos, LocalDate hoje,
                                              int meses) {
        return (int) IntStream.rangeClosed(1, meses)
                .filter(numero -> !matricula.vencimentoDaMensalidade(numero, congelamentos).isAfter(hoje))
                .count();
    }

    private static BigDecimal dinheiro(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }
}
