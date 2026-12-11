package br.pucminas.aval.api;

/** HTTP headers shared by the internal APIs. */
public final class Cabecalhos {

    /** Required by every call with effect (section 14). */
    public static final String IDEMPOTENCIA = "Idempotency-Key";
    /** Service authentication of the internal routes (section 17). */
    public static final String CHAVE_SERVICO = "X-Chave-Servico";

    private Cabecalhos() {
    }
}
