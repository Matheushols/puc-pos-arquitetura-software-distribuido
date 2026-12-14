package br.pucminas.chave.comum;

/** The aggregate does not exist, or the person may not know that it exists. */
public class NaoEncontrado extends ExcecaoDeDominio {

    public NaoEncontrado(String oQue, Object id) {
        super(Natureza.NAO_ENCONTRADA, oQue + " " + id + " não encontrado");
    }
}
