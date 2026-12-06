package br.pucminas.despacha.spi;

/** Version of this contract. The major part only changes when compatibility breaks (RN18). */
public final class Contrato {

    public static final String VERSAO = "1.0";

    private Contrato() {
    }

    /** Major part of a version such as "1.0" or "2.3"; -1 when the text is not a version. */
    public static int versaoMaior(String versao) {
        if (versao == null) {
            return -1;
        }
        String maior = versao.strip().split("\\.", 2)[0];
        try {
            return Integer.parseInt(maior);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
