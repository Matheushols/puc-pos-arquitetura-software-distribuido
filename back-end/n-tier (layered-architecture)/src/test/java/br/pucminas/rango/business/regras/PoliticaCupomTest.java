package br.pucminas.rango.business.regras;

import br.pucminas.rango.business.excecao.CupomInvalidoException;
import br.pucminas.rango.model.Cupom;
import br.pucminas.rango.model.TipoCupom;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;

import static br.pucminas.rango.DadosDeTeste.AGORA;
import static br.pucminas.rango.DadosDeTeste.bemVindo10;
import static br.pucminas.rango.DadosDeTeste.dinheiro;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PoliticaCupomTest {

    private static final Instant VALIDADE = Instant.parse("2027-12-31T23:59:59Z");

    private final PoliticaCupom politica = new PoliticaCupom();

    @Test
    void percentualRespeitaOTeto() { // T07
        Cupom cupom = new Cupom("DEZ", TipoCupom.PERCENTUAL, dinheiro("10"), dinheiro("15.00"), BigDecimal.ZERO, VALIDADE, 10);

        assertThat(politica.desconto(cupom, dinheiro("200.00"), dinheiro("5.00"))).isEqualByComparingTo("15.00");
    }

    @Test
    void percentualAbaixoDoTetoArredondaParaDuasCasas() {
        assertThat(politica.desconto(bemVindo10(), dinheiro("86.30"), dinheiro("10.20"))).isEqualByComparingTo("8.63");
    }

    @Test
    void percentualSemTetoNaoLimita() {
        Cupom cupom = new Cupom("METADE", TipoCupom.PERCENTUAL, dinheiro("50"), null, BigDecimal.ZERO, VALIDADE, 10);

        assertThat(politica.desconto(cupom, dinheiro("100.00"), dinheiro("5.00"))).isEqualByComparingTo("50.00");
    }

    @Test
    void valorFixoNaoPassaDoSubtotal() { // T08
        Cupom cupom = new Cupom("TRINTA", TipoCupom.VALOR_FIXO, dinheiro("30.00"), null, BigDecimal.ZERO, VALIDADE, 10);

        assertThat(politica.desconto(cupom, dinheiro("20.00"), dinheiro("5.00"))).isEqualByComparingTo("20.00");
    }

    @Test
    void freteGratisDescontaATaxaDeEntrega() {
        Cupom cupom = new Cupom("FRETEGRATIS", TipoCupom.FRETE_GRATIS, null, null, dinheiro("50.00"), VALIDADE, 500);

        assertThat(politica.desconto(cupom, dinheiro("86.30"), dinheiro("10.20"))).isEqualByComparingTo("10.20");
    }

    @Test
    void aceitaCupomQueAtendeTodasAsCondicoes() {
        assertThatCode(() -> politica.validar(bemVindo10(), dinheiro("86.30"), false, AGORA)).doesNotThrowAnyException();
    }

    @Test
    void recusaCupomJaUsadoPeloCliente() { // T09
        assertThatThrownBy(() -> politica.validar(bemVindo10(), dinheiro("86.30"), true, AGORA))
                .isInstanceOf(CupomInvalidoException.class)
                .hasMessageContaining("já foi usado por este cliente");
    }

    @Test
    void recusaCupomQueAtingiuOLimiteDeUsos() { // T10
        Cupom cupom = new Cupom("UNICO", TipoCupom.VALOR_FIXO, dinheiro("5.00"), null, BigDecimal.ZERO, VALIDADE, 1);
        cupom.registrarUso();

        assertThatThrownBy(() -> politica.validar(cupom, dinheiro("50.00"), false, AGORA))
                .isInstanceOf(CupomInvalidoException.class)
                .hasMessageContaining("limite de usos");
    }

    @Test
    void recusaCupomExpirado() {
        assertThatThrownBy(() -> politica.validar(bemVindo10(), dinheiro("86.30"), false, VALIDADE.plusSeconds(1)))
                .hasMessageContaining("expirou");
    }

    @Test
    void recusaCupomComSubtotalAbaixoDoMinimoDoCupom() {
        assertThatThrownBy(() -> politica.validar(bemVindo10(), dinheiro("29.99"), false, AGORA))
                .hasMessage("O cupom BEMVINDO10 não pode ser usado: exige subtotal mínimo de R$ 30,00.");
    }

    @Test
    void recusaCupomInativo() {
        Cupom cupom = bemVindo10();
        ReflectionTestUtils.setField(cupom, "ativo", false);

        assertThatThrownBy(() -> politica.validar(cupom, dinheiro("86.30"), false, AGORA))
                .hasMessageContaining("inativo");
    }
}
