package br.pucminas.lastro.pipeline.filtros;

/** The bank account the user chose, as the OFX identifies it (RN03). */
public record IdentificacaoConta(String codigoBanco, String numero) {

    /** Compares digits only, ignoring leading zeros: "0999" is "999" and "12345-6" is "123456". */
    public boolean corresponde(String bankId, String acctId) {
        return mesmoNumero(codigoBanco, bankId) && mesmoNumero(numero, acctId);
    }

    private static boolean mesmoNumero(String esperado, String informado) {
        return informado != null && digitos(esperado).equals(digitos(informado));
    }

    private static String digitos(String texto) {
        String somenteDigitos = texto.replaceAll("\\D", "").replaceFirst("^0+(?=.)", "");
        return somenteDigitos.isEmpty() ? texto.strip() : somenteDigitos;
    }
}
