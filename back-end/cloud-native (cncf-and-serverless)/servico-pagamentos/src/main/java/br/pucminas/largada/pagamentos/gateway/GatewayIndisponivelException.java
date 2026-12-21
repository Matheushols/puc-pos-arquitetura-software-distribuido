package br.pucminas.largada.pagamentos.gateway;

public class GatewayIndisponivelException extends RuntimeException {

    public GatewayIndisponivelException(Throwable causa) {
        super("Gateway de pagamento fora do ar", causa);
    }
}
