package br.pucminas.aval.testes;

/**
 * Valid CPFs whose last digit selects the bureau answer of the simulated bureau (section 19.5).
 * None of them belongs to a real person on purpose: they are generated from the sequence 123456...
 */
public final class CpfsDeTeste {

    /** Score 660, no restriction: the Lucas of section 15. */
    public static final String SCORE_660 = "12345670240";
    /** Score 820. */
    public static final String SCORE_820 = "12345670401";
    /** Score 560. */
    public static final String SCORE_560 = "12345670592";
    /** Score 700 and no restriction (every other final digit). */
    public static final String SCORE_700 = "12345670673";
    /** Score 700 with an active restriction (RN04). */
    public static final String COM_RESTRICAO = "12345671807";
    /** The bureau answers 503 (T19). */
    public static final String BIRO_FORA = "12345670088";
    /** Score 450 (T05). */
    public static final String SCORE_450 = "12345670169";
    /** Another valid CPF with score 700, for a second person. */
    public static final String OUTRA_PESSOA = "12345670754";

    private CpfsDeTeste() {
    }
}
