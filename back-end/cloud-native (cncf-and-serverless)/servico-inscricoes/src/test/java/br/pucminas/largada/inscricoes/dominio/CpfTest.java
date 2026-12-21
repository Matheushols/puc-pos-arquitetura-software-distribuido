package br.pucminas.largada.inscricoes.dominio;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CpfTest {

    @Test
    void confere_os_digitos_verificadores() {
        assertThat(Cpf.valido("529.982.247-25")).isTrue();
        assertThat(Cpf.valido("52998224725")).isTrue();
        assertThat(Cpf.valido("529.982.247-24")).isFalse();
        assertThat(Cpf.valido("111.111.111-11")).isFalse();
        assertThat(Cpf.valido("123")).isFalse();
    }

    @Test
    void o_gerador_dos_testes_produz_cpfs_validos() {
        for (int i = 0; i < 1000; i++) {
            assertThat(Cpf.valido(GeradorDeCpf.de(i))).isTrue();
        }
    }
}
