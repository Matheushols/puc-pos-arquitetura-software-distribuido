package br.pucminas.martelo.aplicacao.portas;

import br.pucminas.martelo.aplicacao.EventoPublicado;

/** Takes an event to every instance. Only after the commit: nobody hears about a bid that was rolled back. */
public interface CanalDeEventos {

    void publicar(EventoPublicado evento);
}
