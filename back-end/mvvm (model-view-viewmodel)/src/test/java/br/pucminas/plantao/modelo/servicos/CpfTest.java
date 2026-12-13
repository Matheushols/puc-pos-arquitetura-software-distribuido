package br.pucminas.plantao.modelo.servicos;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CpfTest {

    @Test
    void conferenciaDosDigitos() {
        assertThat(Cpf.valido("123.456.789-09")).isTrue();
        assertThat(Cpf.valido("12345678900")).isFalse();
        assertThat(Cpf.valido("11111111111")).isFalse();
        assertThat(Cpf.valido("1234")).isFalse();
    }
}
