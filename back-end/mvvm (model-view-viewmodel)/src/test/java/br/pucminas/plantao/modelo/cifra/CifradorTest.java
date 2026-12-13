package br.pucminas.plantao.modelo.cifra;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Section 18, data at rest. */
class CifradorTest {

    private static final String CHAVE = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    private final Cifrador cifrador = new Cifrador(CHAVE);

    @Test
    void cifraEDecifra() {
        String cifrado = cifrador.cifrar("Sérgio Dias");

        assertThat(cifrado).doesNotContain("Sérgio");
        assertThat(cifrador.decifrar(cifrado)).isEqualTo("Sérgio Dias");
    }

    @Test
    void oMesmoTextoGeraCifrasDiferentes() {
        assertThat(cifrador.cifrar("12345678909")).isNotEqualTo(cifrador.cifrar("12345678909"));
    }

    @Test
    void hashDeBuscaEDeterministicoEDependeDaChave() {
        Cifrador outraChave = new Cifrador("ZmVkY2JhOTg3NjU0MzIxMGZlZGNiYTk4NzY1NDMyMTA=");

        assertThat(cifrador.hashDeBusca("12345678909")).hasSize(64)
                .isEqualTo(cifrador.hashDeBusca("12345678909"))
                .isNotEqualTo(outraChave.hashDeBusca("12345678909"));
    }

    @Test
    void recusaChaveAusenteOuCurta() {
        assertThatThrownBy(() -> new Cifrador("")).hasMessageContaining("openssl rand -base64 32");
        assertThatThrownBy(() -> new Cifrador("dHJvcXVl")).hasMessageContaining("32 bytes");
    }
}
