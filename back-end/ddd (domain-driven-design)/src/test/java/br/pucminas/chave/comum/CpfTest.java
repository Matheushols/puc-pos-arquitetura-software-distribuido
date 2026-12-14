package br.pucminas.chave.comum;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CpfTest {

    @Test
    void guardaSoOsDigitosEMascaraNoTexto() {
        Cpf cpf = new Cpf("529.982.247-25");

        assertThat(cpf.numero()).isEqualTo("52998224725");
        assertThat(cpf).hasToString("***.***.***-25");
    }

    @Test
    void recusaDigitoVerificadorErrado() {
        assertThatThrownBy(() -> new Cpf("529.982.247-24")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void recusaDigitosRepetidos() {
        assertThatThrownBy(() -> new Cpf("111.111.111-11")).isInstanceOf(IllegalArgumentException.class);
    }
}
