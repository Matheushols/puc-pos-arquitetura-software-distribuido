package br.pucminas.garagem.plataforma.sql;

import java.util.concurrent.atomic.AtomicInteger;

/** SQL statements of the operation running on this thread. Nothing is counted outside an operation. */
final class ContadorSql {

    private static final ThreadLocal<AtomicInteger> ATUAL = new ThreadLocal<>();

    private ContadorSql() {
    }

    static AtomicInteger iniciar() {
        AtomicInteger contador = new AtomicInteger();
        ATUAL.set(contador);
        return contador;
    }

    static void encerrar() {
        ATUAL.remove();
    }

    static void somar() {
        AtomicInteger contador = ATUAL.get();
        if (contador != null) {
            contador.incrementAndGet();
        }
    }
}
