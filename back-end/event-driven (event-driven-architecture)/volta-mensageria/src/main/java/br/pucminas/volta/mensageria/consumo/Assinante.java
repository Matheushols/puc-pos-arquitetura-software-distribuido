package br.pucminas.volta.mensageria.consumo;

/** A service's subscription: the routes its incoming events go through. One bean per consumer name. */
public interface Assinante {

    Rotas rotas();
}
