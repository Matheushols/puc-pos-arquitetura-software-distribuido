package br.pucminas.pulso.matriculas.negocio;

import br.pucminas.pulso.matriculas.dominio.Matricula;
import br.pucminas.pulso.matriculas.dominio.Periodo;
import br.pucminas.pulso.matriculas.dominio.StatusMatricula;
import br.pucminas.pulso.matriculas.negocio.erros.CongelamentoNaoPermitidoException;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** RN04: 7 to 30 days per enrollment year, in one or more freezes, only for an active enrollment that is up to date. */
public final class RegrasDeCongelamento {

    static final int DIAS_MINIMOS = 7;
    static final int DIAS_POR_ANO = 30;

    private RegrasDeCongelamento() {
    }

    public static void validar(Matricula matricula, List<Periodo> anteriores, Periodo novo, LocalDate hoje,
                               boolean alunoEmDia) {
        exigir(matricula.getStatus() == StatusMatricula.ATIVA,
                "a matrícula está %s.".formatted(matricula.getStatus()));
        exigir(alunoEmDia, "há mensalidade em atraso.");
        exigir(!novo.inicio().isBefore(hoje), "o congelamento não pode começar no passado.");
        exigir(novo.dias() >= DIAS_MINIMOS, "o mínimo é de %d dias.".formatted(DIAS_MINIMOS));
        exigir(anteriores.stream().noneMatch(novo::sobrepoe), "o período se sobrepõe a outro congelamento.");
        int usados = diasUsadosNoAnoDaMatricula(matricula.getInicio(), anteriores, novo.inicio());
        exigir(usados + novo.dias() <= DIAS_POR_ANO,
                "restam %d dias de congelamento neste ano da matrícula.".formatted(Math.max(0, DIAS_POR_ANO - usados)));
    }

    /** The enrollment year is counted from the enrollment date, not the calendar year. */
    private static int diasUsadosNoAnoDaMatricula(LocalDate inicioMatricula, List<Periodo> anteriores, LocalDate dia) {
        LocalDate inicioDoAno = inicioMatricula.plusYears(ChronoUnit.YEARS.between(inicioMatricula, dia));
        Periodo anoDaMatricula = new Periodo(inicioDoAno, inicioDoAno.plusYears(1).minusDays(1));
        return anteriores.stream()
                .filter(periodo -> anoDaMatricula.contem(periodo.inicio()))
                .mapToInt(Periodo::dias)
                .sum();
    }

    private static void exigir(boolean condicao, String motivo) {
        if (!condicao) {
            throw new CongelamentoNaoPermitidoException("Congelamento não permitido: " + motivo);
        }
    }
}
