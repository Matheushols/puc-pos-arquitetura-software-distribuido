package br.pucminas.bloco.casosdeuso.reserva;

import br.pucminas.bloco.casosdeuso.comum.SaidaComum;
import br.pucminas.bloco.entidades.AreaComum;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

public interface SaidaReserva extends SaidaComum {

    void apresentar(RespostaReserva resposta);

    /** RN11, with the nearest free days of the same kind (weekend or weekday). */
    void areaIndisponivel(AreaComum area, LocalDate dia, List<LocalDate> datasLivres);

    /** RN10. */
    void antecedenciaInvalida(int minimaDias, int maximaDias);

    /** RN12. */
    void limiteMensalAtingido(AreaComum area, YearMonth mes);
}
