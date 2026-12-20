package br.pucminas.balcao.catalogo.busca;

/** RN01 to RN04. */
public enum ClasseDispensacao {
    LIVRE, RECEITA_SIMPLES, ANTIMICROBIANO, CONTROLE_ESPECIAL;

    /** RN02: controlled products show up in the search, without the buy button. */
    public boolean vendivelPeloApp() {
        return this != CONTROLE_ESPECIAL;
    }

    /** RN03: an antimicrobial is ordered in the app but paid at the store, after the prescription is checked. */
    public boolean pagaPeloApp() {
        return this == LIVRE || this == RECEITA_SIMPLES;
    }

    public boolean exigeReceita() {
        return this != LIVRE;
    }
}
