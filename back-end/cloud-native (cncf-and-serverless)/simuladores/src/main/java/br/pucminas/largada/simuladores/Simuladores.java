package br.pucminas.largada.simuladores;

/** One image, one simulator per Job: the first argument picks it (section 22.7). */
public final class Simuladores {

    private Simuladores() {
    }

    public static void main(String[] args) throws Exception {
        // The photographer sends to the storage with the public host in the header, which the JDK client guards.
        System.setProperty("jdk.httpclient.allowRestrictedHeaders", "host");
        Ambiente ambiente = Ambiente.doSistema();
        String qual = args.length > 0 ? args[0] : "";
        switch (qual) {
            case "tapetes" -> new Tapetes(ambiente).correr();
            case "fotografo" -> new Fotografo(ambiente).fotografar();
            default -> {
                System.err.println("Uso: simuladores tapetes|fotografo");
                System.exit(2);
            }
        }
    }
}
