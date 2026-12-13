package br.pucminas.plantao.apresentacao.observavel;

/**
 * Section 8.2: an action the screen may fire, and whether it may fire now. The View binds a button's click to
 * {@link #executar()} and its enabled state to {@link #habilitado()}; it never decides by itself.
 */
public interface Comando {

    void executar();

    Propriedade<Boolean> habilitado();

    static Comando de(Runnable acao, Propriedade<Boolean> habilitado) {
        return new Comando() {
            @Override
            public void executar() {
                if (Boolean.TRUE.equals(habilitado.get())) {
                    acao.run();
                }
            }

            @Override
            public Propriedade<Boolean> habilitado() {
                return habilitado;
            }
        };
    }

    static Comando sempre(Runnable acao) {
        return de(acao, new Propriedade<>(true));
    }
}
