package br.pucminas.lastro.aplicacao.excecao;

/** RN02: an identical file was already imported into the same account. */
public class ArquivoJaImportadoException extends RuntimeException {

    public ArquivoJaImportadoException(long importacaoId) {
        super("Este arquivo já foi importado nesta conta (importação %d).".formatted(importacaoId));
    }
}
