package br.pucminas.navalha.modelo.dados;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** What the client is about to confirm, and the deposit that clients with too many no-shows pay (RN09). */
public record ResumoConfirmacao(String slug, String salao, long servicoId, String servico, int duracaoMin,
                                Long profissionalId, String profissional, LocalDateTime inicio, BigDecimal preco,
                                BigDecimal sinalSeExigido, int percentualSinal) {
}
