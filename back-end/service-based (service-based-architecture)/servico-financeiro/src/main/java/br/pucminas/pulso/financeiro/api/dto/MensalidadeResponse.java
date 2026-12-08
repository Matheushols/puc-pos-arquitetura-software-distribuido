package br.pucminas.pulso.financeiro.api.dto;

import br.pucminas.pulso.financeiro.dominio.Encargos;
import br.pucminas.pulso.financeiro.dominio.Mensalidade;
import br.pucminas.pulso.financeiro.dominio.StatusMensalidade;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A monthly fee with its value updated to today: what the student would pay now. */
public record MensalidadeResponse(Long id, Long matriculaId, int numero, LocalDate vencimento, LocalDate inicioAtraso,
                                  BigDecimal valor, StatusMensalidade status, long diasDeAtraso, BigDecimal multa,
                                  BigDecimal juros, BigDecimal valorAtualizado) {

    public static MensalidadeResponse de(Mensalidade mensalidade, Encargos hoje) {
        return new MensalidadeResponse(mensalidade.getId(), mensalidade.getMatriculaId(), mensalidade.getNumero(),
                mensalidade.getVencimento(), mensalidade.getInicioAtraso(), mensalidade.getValor(),
                mensalidade.getStatus(), hoje.diasDeAtraso(), hoje.multa(), hoje.juros(), hoje.total());
    }

    public static MensalidadeResponse semEncargos(Mensalidade mensalidade) {
        return de(mensalidade, new Encargos(mensalidade.getValor(), BigDecimal.ZERO.setScale(2),
                BigDecimal.ZERO.setScale(2), 0));
    }
}
