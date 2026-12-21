package br.pucminas.largada.pagamentos.dados;

import java.math.BigDecimal;
import java.util.UUID;

public record Pagamento(UUID inscricaoId, String idExterno, BigDecimal valor, String meio, String qrCode, Status status) {

    public enum Status {
        PENDENTE, PAGO, ESTORNADO
    }
}
