package br.pucminas.chave.vistorias.dominio;

/** From best to worst. Natural wear of use is a state of its own, so it never becomes a repair (RN-V02). */
public enum EstadoItem {
    NOVO,
    BOM,
    DESGASTE_NATURAL,
    DANIFICADO;

    /** RN-V02: damaged now and not damaged at the entry. */
    public boolean exigeReparoEmRelacaoA(EstadoItem naEntrada) {
        return this == DANIFICADO && naEntrada != DANIFICADO;
    }
}
