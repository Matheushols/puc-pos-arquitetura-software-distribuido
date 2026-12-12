package br.pucminas.navalha.modelo.dados;

import br.pucminas.navalha.modelo.entidades.StatusAgendamento;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** RF09: what the cancellation link shows. An unknown token gives an invalid summary, never an error page. */
public record ResumoCancelamento(boolean valido, String token, String salao, String slug, String servico,
                                 String profissional, LocalDateTime inicio, StatusAgendamento status,
                                 boolean cancelavel, boolean semCusto, BigDecimal sinal) {

    public static ResumoCancelamento invalido(String token) {
        return new ResumoCancelamento(false, token, null, null, null, null, null, null, false, false, BigDecimal.ZERO);
    }
}
