package br.pucminas.despacha.nucleo.cep;

import br.pucminas.despacha.nucleo.RepositoriosEmMemoria;
import br.pucminas.despacha.nucleo.erros.CepNaoEncontradoException;
import br.pucminas.despacha.spi.Local;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ResolvedorCepTest {

    private final ResolvedorCep resolvedor = new ResolvedorCep(new RepositoriosEmMemoria().ceps);

    @Test
    void resolveODestinoComCidadeCapitalECoordenadas() {
        assertThat(resolvedor.resolver("40140-110")).isEqualTo(new Local("40140110", "BA", "Salvador", true,
                new BigDecimal("-12.9714"), new BigDecimal("-38.5014")));
        assertThat(resolvedor.resolver("39400001").capital()).isFalse();
    }

    @Test
    void cepSemFaixaConhecida() { // T05
        assertThatThrownBy(() -> resolvedor.resolver("99999999"))
                .isInstanceOf(CepNaoEncontradoException.class)
                .hasMessage("O CEP 99999999 não está em nenhuma faixa conhecida.");
    }

    @Test
    void cepQueNaoTemOitoDigitos() {
        assertThatThrownBy(() -> resolvedor.resolver("4014011")).isInstanceOf(CepNaoEncontradoException.class);
        assertThatThrownBy(() -> resolvedor.resolver("abcdefgh")).isInstanceOf(CepNaoEncontradoException.class);
        assertThatThrownBy(() -> resolvedor.resolver(null)).isInstanceOf(CepNaoEncontradoException.class);
    }

    @Test
    void faixasNaoPodemSeSobrepor() {
        FaixaCep.verificarSemSobreposicao(new RepositoriosEmMemoria().ceps.faixas());
        assertThatThrownBy(() -> FaixaCep.verificarSemSobreposicao(List.of(
                new FaixaCep("30000000", "31999999", "Belo Horizonte"), new FaixaCep("31999999", "32000000", "Contagem"))))
                .hasMessage("Faixas de CEP sobrepostas: Belo Horizonte e Contagem");
        assertThatThrownBy(() -> FaixaCep.verificarSemSobreposicao(List.of(new FaixaCep("2", "1", "X"))))
                .hasMessageContaining("invertida");
    }
}
