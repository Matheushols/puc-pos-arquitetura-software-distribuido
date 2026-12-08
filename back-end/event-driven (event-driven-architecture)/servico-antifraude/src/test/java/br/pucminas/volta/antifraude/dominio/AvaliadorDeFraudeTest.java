package br.pucminas.volta.antifraude.dominio;

import br.pucminas.volta.antifraude.dominio.regras.CompraMuitoAcimaDaMedia;
import br.pucminas.volta.antifraude.dominio.regras.MuitasComprasEmUmaHora;
import br.pucminas.volta.antifraude.dominio.regras.PrimeiraCompraAlta;
import br.pucminas.volta.eventos.antifraude.Resultado;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** RN08 without Spring, Kafka or Redis. */
class AvaliadorDeFraudeTest {

    private final AvaliadorDeFraude avaliador = AvaliadorDeFraude.padrao();

    @Test
    void compraComumEAprovada() {
        var veredito = avaliador.avaliar(compra("399.90"), new Historico(1, 0, BigDecimal.ZERO));

        assertThat(veredito.resultado()).isEqualTo(Resultado.APROVADA);
        assertThat(veredito.regrasDisparadas()).isEmpty();
    }

    @Test
    void seisComprasNaJanelaDisparamARegra1() {
        assertThat(avaliador.avaliar(compra("10.00"), new Historico(6, 5, new BigDecimal("10"))).regrasDisparadas())
                .containsExactly(MuitasComprasEmUmaHora.NOME);
        assertThat(avaliador.avaliar(compra("10.00"), new Historico(5, 4, new BigDecimal("10"))).resultado())
                .isEqualTo(Resultado.APROVADA);
    }

    @Test
    void primeiraCompraDe3000e01ESuspeita() {
        var veredito = avaliador.avaliar(compra("3000.01"), new Historico(1, 0, BigDecimal.ZERO));

        assertThat(veredito.resultado()).isEqualTo(Resultado.SUSPEITA);
        assertThat(veredito.regrasDisparadas()).containsExactly(PrimeiraCompraAlta.NOME);
    }

    @Test
    void primeiraCompraDeExatamente3000NaoDispara() {
        assertThat(avaliador.avaliar(compra("3000.00"), new Historico(1, 0, BigDecimal.ZERO)).resultado())
                .isEqualTo(Resultado.APROVADA);
    }

    @Test
    void compraAcimaDeDezVezesAMediaComTresAnterioresDisparaARegra3() {
        var veredito = avaliador.avaliar(compra("1000.01"), new Historico(1, 3, new BigDecimal("100.00")));

        assertThat(veredito.regrasDisparadas()).containsExactly(CompraMuitoAcimaDaMedia.NOME);
    }

    @Test
    void regra3PrecisaDePeloMenosTresAnteriores() {
        assertThat(avaliador.avaliar(compra("5000.00"), new Historico(1, 2, new BigDecimal("100.00"))).resultado())
                .isEqualTo(Resultado.APROVADA);
        assertThat(avaliador.avaliar(compra("1000.00"), new Historico(1, 3, new BigDecimal("100.00"))).resultado())
                .as("exatamente 10 vezes não é maior que 10 vezes").isEqualTo(Resultado.APROVADA);
    }

    @Test
    void variasRegrasPodemDispararJuntas() {
        var veredito = avaliador.avaliar(compra("9000.00"), new Historico(6, 0, BigDecimal.ZERO));

        assertThat(veredito.regrasDisparadas()).containsExactly(MuitasComprasEmUmaHora.NOME, PrimeiraCompraAlta.NOME);
    }

    private static CompraEmAvaliacao compra(String valor) {
        return new CompraEmAvaliacao(UUID.randomUUID(), UUID.randomUUID(), new BigDecimal(valor), Instant.now());
    }
}
