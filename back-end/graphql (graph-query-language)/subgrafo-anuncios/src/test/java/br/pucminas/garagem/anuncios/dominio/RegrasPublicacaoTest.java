package br.pucminas.garagem.anuncios.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RegrasPublicacaoTest {

    private static final String FOTO = "https://img.garagem.exemplo/1.jpg";

    @ParameterizedTest
    @CsvSource({"false,1,false", "false,2,true", "false,3,true", "true,500,false"})
    void rn01LimiteDoParticular(boolean lojista, int ativos, boolean recusado) {
        assertThat(RegrasPublicacao.limite(lojista, ativos).isPresent()).isEqualTo(recusado);
    }

    @ParameterizedTest
    @CsvSource({"4999.99,true", "5000.00,false", "5000000.00,false", "5000000.01,true"})
    void rn02FaixaDePreco(BigDecimal preco, boolean recusado) {
        assertThat(RegrasPublicacao.preco("preco", preco).isPresent()).isEqualTo(recusado);
    }

    @Test
    void rn03ALimiteDeFotosContaAsJaGuardadas() {
        assertThat(RegrasPublicacao.fotos(0, Collections.nCopies(20, FOTO))).isEmpty();
        assertThat(RegrasPublicacao.fotos(18, Collections.nCopies(3, FOTO)))
                .hasValueSatisfying(v -> assertThat(v.codigo()).isEqualTo(CodigoErro.FOTOS_DEMAIS));
        assertThat(RegrasPublicacao.fotos(0, List.of("http://img.garagem.exemplo/1.jpg"))).isPresent();
        assertThat(RegrasPublicacao.fotos(0, List.of("javascript:alert(1)"))).isPresent();
    }

    @Test
    void rn04SoOFinalDaPlaca() {
        assertThat(RegrasPublicacao.finalDaPlaca("RTA1B47")).isEqualTo(7);
        assertThat(RegrasPublicacao.finalDaPlaca("ABC1230")).isZero();
    }

    @Test
    void cadaCampoInvalidoTemASuaViolacao() {
        NovoAnuncio invalido = new NovoAnuncio(" ", "Fiat", "Uno", "123", new BigDecimal("1"), 1900, -1,
                Cambio.MANUAL, "Contagem", "XYZ", List.of(), List.of());
        assertThat(RegrasPublicacao.dados(invalido)).extracting(v -> v.campo().getLast())
                .containsExactly("titulo", "codigoFipe", "placa", "ano", "quilometragem", "preco");
    }

    @ParameterizedTest
    @CsvSource({"RASCUNHO,ATIVO,true", "RASCUNHO,PAUSADO,false", "ATIVO,PAUSADO,true", "ATIVO,VENDIDO,true",
        "ATIVO,SUSPENSO,true", "PAUSADO,ATIVO,true", "PAUSADO,VENDIDO,false", "SUSPENSO,ATIVO,true",
        "VENDIDO,ATIVO,false"})
    void cicloDeVidaDaSecao171(StatusAnuncio origem, StatusAnuncio destino, boolean permitido) {
        assertThat(origem.podeIrPara(destino)).isEqualTo(permitido);
    }
}
