package br.pucminas.lastro.pipeline.filtros;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

/** Sample statements from src/test/resources/extratos. */
public final class Extratos {

    public static final String SECAO_14 = "torra-mineira-2026-11-09-a-13.ofx";
    public static final IdentificacaoConta CONTA_SECAO_14 = new IdentificacaoConta("999", "12345-6");

    private Extratos() {
    }

    public static byte[] ler(String nome) {
        try (InputStream arquivo = Extratos.class.getResourceAsStream("/extratos/" + nome)) {
            if (arquivo == null) {
                throw new IllegalArgumentException("Extrato de exemplo inexistente: " + nome);
            }
            return arquivo.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
