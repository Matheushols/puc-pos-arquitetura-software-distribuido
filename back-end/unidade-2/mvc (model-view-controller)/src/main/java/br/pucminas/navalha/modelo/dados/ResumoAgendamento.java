package br.pucminas.navalha.modelo.dados;

import br.pucminas.navalha.modelo.entidades.StatusAgendamento;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** A booking as the client sees it after booking: confirmation, or the pending deposit (RF08). */
public record ResumoAgendamento(long id, String slug, String salao, String servico, String profissional, String cliente,
                                String email, LocalDateTime inicio, BigDecimal preco, BigDecimal sinal,
                                BigDecimal aPagarNoSalao, StatusAgendamento status, String idPix,
                                LocalDateTime prazoDoSinal) {

    public boolean aguardaSinal() {
        return status == StatusAgendamento.AGUARDANDO_SINAL;
    }
}
