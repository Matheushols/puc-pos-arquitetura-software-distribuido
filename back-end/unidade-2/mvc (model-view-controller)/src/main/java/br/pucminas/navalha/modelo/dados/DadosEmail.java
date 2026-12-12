package br.pucminas.navalha.modelo.dados;

import br.pucminas.navalha.modelo.entidades.StatusAgendamento;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** RF14: what the confirmation, reminder and cancellation e-mails show. */
public record DadosEmail(long agendamentoId, String email, String cliente, String salao, String servico,
                         String profissional, LocalDateTime inicio, BigDecimal preco, BigDecimal sinal,
                         BigDecimal aPagarNoSalao, StatusAgendamento status, String tokenCancelamento) {
}
