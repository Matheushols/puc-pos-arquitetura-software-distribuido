package br.pucminas.aval.fluxo;

/** Names shared by whoever starts the flow and whoever runs it. */
public final class Concessao {

    /** Task queue polled by the orchestrator's workers. */
    public static final String FILA = "concessao";
    private static final String PREFIXO_ID = "concessao-";

    private Concessao() {
    }

    /**
     * The workflow id per CPF enforces RN02 in the engine itself: two running processes cannot share an id. The CPF goes
     * in as its keyed hash, so the panel and the history never show it (section 6.2).
     */
    public static String idDoFluxo(String hashDoCpf) {
        return PREFIXO_ID + hashDoCpf.substring(0, 32);
    }
}
