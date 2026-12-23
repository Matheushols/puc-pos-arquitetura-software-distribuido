package br.coop.sol.exemplo;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/** The file the reader imports in section 22.6 is the one the generator writes. */
class SolDoSertaoTest {

    private static final Path ARQUIVO = Path.of("../exemplos/compensacao-2027-04.csv");

    @Test
    void arquivoDeExemploEstaEmDia() throws IOException {
        String gerado = SolDoSertao.relatorioDeCompensacao();
        if (Boolean.getBoolean("exemplo.gravar")) {
            Files.writeString(ARQUIVO, gerado);
        }

        assertThat(Files.readString(ARQUIVO)).isEqualTo(gerado);
    }
}
