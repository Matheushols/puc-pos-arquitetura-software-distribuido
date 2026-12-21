package br.pucminas.largada.inscricoes.pagamentos;

public class PagamentosIndisponiveisException extends RuntimeException {

    public PagamentosIndisponiveisException(Throwable causa) {
        super("Pagamentos ou o gateway de pagamento fora do ar", causa);
    }
}
