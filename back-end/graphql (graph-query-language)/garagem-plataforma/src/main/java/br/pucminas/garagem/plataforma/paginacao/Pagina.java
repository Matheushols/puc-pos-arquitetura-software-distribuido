package br.pucminas.garagem.plataforma.paginacao;

import br.pucminas.garagem.plataforma.erros.ErroDeOperacao;

/** The {@code first} and {@code after} arguments of a connection. */
public record Pagina(int primeiros, Cursor depoisDe) {

    private static final int MAXIMO = 100;

    public static Pagina de(int first, String after) {
        if (first < 1 || first > MAXIMO) {
            throw ErroDeOperacao.entradaInvalida("first precisa ficar entre 1 e " + MAXIMO);
        }
        return new Pagina(first, Cursor.decodificar(after));
    }

    /** One more than asked, to know whether there is a next page without a second query. */
    public int limite() {
        return primeiros + 1;
    }
}
