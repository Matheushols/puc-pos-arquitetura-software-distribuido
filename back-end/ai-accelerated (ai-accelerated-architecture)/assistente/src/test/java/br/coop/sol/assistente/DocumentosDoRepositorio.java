package br.coop.sol.assistente;

import br.coop.sol.assistente.documentos.PastaDeDocumentos;

import java.nio.file.Path;

/** The real docs/ of this repository. */
public final class DocumentosDoRepositorio {

    public static final PastaDeDocumentos PASTA =
            new PastaDeDocumentos(new PropriedadesDoAssistente(Path.of("../docs"), 5));

    private DocumentosDoRepositorio() {
    }
}
