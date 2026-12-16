package br.pucminas.bloco.casosdeuso.memoria;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A spy presenter for any output port: it records every call. {@code SaidaFechamentoEspia} is the hand-written
 * one of section 18.3; this one saves writing one per use case.
 */
public final class Espiao<T> {

    public record Chamada(String metodo, List<Object> argumentos) {
    }

    private final List<Chamada> chamadas = new ArrayList<>();
    private final T saida;

    private Espiao(Class<T> tipo) {
        this.saida = tipo.cast(Proxy.newProxyInstance(tipo.getClassLoader(), new Class<?>[]{tipo},
                (proxy, metodo, argumentos) -> {
                    if (metodo.getDeclaringClass() == Object.class) return metodo.invoke(this, argumentos);
                    chamadas.add(new Chamada(metodo.getName(),
                            argumentos == null ? List.of() : Arrays.asList(argumentos)));
                    return null;
                }));
    }

    public static <T> Espiao<T> de(Class<T> tipo) {
        return new Espiao<>(tipo);
    }

    public T saida() {
        return saida;
    }

    /** The name of the only call the use case made. */
    public String metodo() {
        return unica().metodo();
    }

    public Object argumento(int posicao) {
        return unica().argumentos().get(posicao);
    }

    /** What the use case presented on success. */
    public <R> R resposta(Class<R> tipo) {
        Chamada chamada = unica();
        if (!chamada.metodo().equals("apresentar")) {
            throw new AssertionError("esperava apresentar, mas o caso de uso chamou " + chamada);
        }
        return tipo.cast(chamada.argumentos().getFirst());
    }

    private Chamada unica() {
        if (chamadas.size() != 1) throw new AssertionError("esperava uma chamada, houve " + chamadas);
        return chamadas.getFirst();
    }
}
