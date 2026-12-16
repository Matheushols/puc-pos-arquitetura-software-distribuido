package br.pucminas.hospeda.webhooks;

import br.pucminas.hospeda.dominio.ExcecaoDeNegocio;

/** Section 19, API7: a webhook URL that is not public HTTPS, or that resolves to an internal address. */
public class UrlNaoPermitida extends ExcecaoDeNegocio {

    public UrlNaoPermitida(String mensagem) {
        super(mensagem);
    }
}
