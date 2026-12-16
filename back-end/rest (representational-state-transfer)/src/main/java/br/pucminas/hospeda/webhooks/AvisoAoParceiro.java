package br.pucminas.hospeda.webhooks;

/** Tells a partner, outside the API, that the webhooks to one of its URLs were given up. */
public interface AvisoAoParceiro {

    void entregaDesistida(String parceiroId, String url, String evento, int tentativas);
}
