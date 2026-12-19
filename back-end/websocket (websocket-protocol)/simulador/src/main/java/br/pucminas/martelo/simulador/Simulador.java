package br.pucminas.martelo.simulador;

/** MODO=carga (default) measures the delivery to thousands of clients; MODO=exemplo replays section 16. */
public final class Simulador {

    private Simulador() {
    }

    public static void main(String[] args) throws Exception {
        Configuracao configuracao = Configuracao.doAmbiente(System.getenv());
        boolean aprovado = switch (configuracao.modo()) {
            case "carga" -> new Carga(configuracao).executar();
            case "exemplo" -> new Exemplo(configuracao).executar();
            default -> throw new IllegalArgumentException("MODO deve ser carga ou exemplo");
        };
        System.exit(aprovado ? 0 : 1);
    }
}
