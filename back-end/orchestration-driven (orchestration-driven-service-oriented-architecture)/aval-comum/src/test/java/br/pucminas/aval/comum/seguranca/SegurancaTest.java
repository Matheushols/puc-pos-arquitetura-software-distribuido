package br.pucminas.aval.comum.seguranca;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SegurancaTest {

    @Test
    void cpfComDigitosVerificadores() {
        assertThat(Cpf.valido("529.982.247-25")).isTrue();
        assertThat(Cpf.valido("52998224726")).isFalse();
        assertThat(Cpf.valido("111.111.111-11")).isFalse();
        assertThat(Cpf.valido("123")).isFalse();
        assertThat(Cpf.mascarado("52998224725")).isEqualTo("***.***.***-25");
    }

    @Test
    void hashIgualParaOMesmoCpfEmFormatosDiferentes() {
        var hash = new HashDeCpf("segredo-de-teste-123");
        assertThat(hash.de("529.982.247-25")).isEqualTo(hash.de("52998224725")).hasSize(64);
        assertThat(new HashDeCpf("outro-segredo-12345").de("52998224725")).isNotEqualTo(hash.de("52998224725"));
    }

    @Test
    void cifraIdaEVolta() {
        var cifrador = new Cifrador("segredo-de-teste-123");
        String cifrado = cifrador.cifrarTexto("lucas@ok");
        assertThat(cifrado).isNotEqualTo(cifrador.cifrarTexto("lucas@ok"));
        assertThat(cifrador.decifrarTexto(cifrado)).isEqualTo("lucas@ok");
    }
}
