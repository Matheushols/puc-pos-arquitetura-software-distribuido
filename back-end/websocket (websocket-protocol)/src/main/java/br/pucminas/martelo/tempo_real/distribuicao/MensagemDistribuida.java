package br.pucminas.martelo.tempo_real.distribuicao;

import br.pucminas.martelo.aplicacao.EventoPublicado;

/** {@code publicadaEm} in epoch milliseconds, to measure how long the Pub/Sub takes. */
record MensagemDistribuida(EventoPublicado evento, long publicadaEm) {

    static String canal(String leilao, int lote) {
        return "lote:" + leilao + ":" + lote;
    }

    static String canaisDoLeilao(String leilao) {
        return "lote:" + leilao + ":*";
    }
}
