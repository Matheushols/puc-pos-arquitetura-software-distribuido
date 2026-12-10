package br.pucminas.plateia.unidade.pagamento;

/** What the (simulated) payment provider posts to the webhook. */
public record NotificacaoPagamento(String idPagamento, String reservaId, Status status) {

    public enum Status { CONFIRMADO, RECUSADO }
}
