package br.pucminas.despacha.spi;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ContratoTest {

    @Test
    void extraiAVersaoMaior() {
        assertThat(Contrato.versaoMaior(Contrato.VERSAO)).isEqualTo(1);
        assertThat(Contrato.versaoMaior("2.3")).isEqualTo(2);
        assertThat(Contrato.versaoMaior("abc")).isEqualTo(-1);
        assertThat(Contrato.versaoMaior(null)).isEqualTo(-1);
    }

    @Test
    void descricaoExigeIdentidadeECopiaOEsquema() {
        assertThatThrownBy(() -> new DescricaoPlugin(" ", "Nome", "1.0.0", "1.0", List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(new DescricaoPlugin("x", "X", "1.0.0", "1.0", null).esquemaConfiguracao()).isEmpty();
    }

    @Test
    void pacoteSabeOMaiorLadoEASomaDasDimensoes() {
        Pacote pacote = new Pacote(30, 20, 15, new BigDecimal("1.80"), new BigDecimal("2.00"));
        assertThat(pacote.maiorLado()).isEqualTo(30);
        assertThat(pacote.somaDimensoes()).isEqualTo(65);
    }

    @Test
    void leitorDeConfiguracaoFalhaComMensagemLegivel() {
        LeitorConfiguracao leitor = LeitorConfiguracao.de(Map.of("taxa", "abc", "tabela", "1;2", "vazio", " "));
        assertThatThrownBy(() -> leitor.decimal("taxa")).isInstanceOf(ConfiguracaoInvalidaException.class)
                .hasMessageContaining("taxa");
        assertThatThrownBy(() -> leitor.texto("vazio")).hasMessage("O campo vazio é obrigatório.");
        assertThatThrownBy(() -> leitor.decimais("tabela", ";", 5)).hasMessageContaining("5 valores");
        assertThat(LeitorConfiguracao.de(Map.of("ufs", "SP, RJ,,ES")).lista("ufs", ",")).containsExactly("SP", "RJ", "ES");
    }
}
