package br.pucminas.rango.business;

import br.pucminas.rango.business.comando.NovoCupom;
import br.pucminas.rango.business.excecao.RecursoDuplicadoException;
import br.pucminas.rango.business.excecao.RecursoNaoEncontradoException;
import br.pucminas.rango.business.excecao.RegraNegocioException;
import br.pucminas.rango.model.Cupom;
import br.pucminas.rango.model.TipoCupom;
import br.pucminas.rango.persistence.CupomRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static br.pucminas.rango.DadosDeTeste.dinheiro;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CupomServiceTest {

    private static final Instant VALIDADE = Instant.parse("2027-06-30T23:59:59Z");

    @Mock
    private CupomRepository cupons;
    @InjectMocks
    private CupomService service;

    @Test
    void cadastraFreteGratisSemValorComCodigoEmMaiusculas() {
        when(cupons.save(any(Cupom.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

        Cupom cupom = service.cadastrar(new NovoCupom("fretegratis", TipoCupom.FRETE_GRATIS, dinheiro("9.99"),
                dinheiro("1.00"), dinheiro("50.00"), VALIDADE, 500));

        assertThat(cupom.getCodigo()).isEqualTo("FRETEGRATIS");
        assertThat(cupom.getValor()).isNull();
        assertThat(cupom.getValorMaximoDesconto()).isNull();
        assertThat(cupom.isAtivo()).isTrue();
    }

    @Test
    void percentualPrecisaDeValorEntreZeroECem() {
        NovoCupom invalido = new NovoCupom("DOBRO", TipoCupom.PERCENTUAL, dinheiro("150"), null, null, VALIDADE, 1);

        assertThatThrownBy(() -> service.cadastrar(invalido)).isInstanceOf(RegraNegocioException.class);
    }

    @Test
    void valorFixoPrecisaDeValorPositivo() {
        NovoCupom invalido = new NovoCupom("NADA", TipoCupom.VALOR_FIXO, BigDecimal.ZERO, null, null, VALIDADE, 1);

        assertThatThrownBy(() -> service.cadastrar(invalido)).isInstanceOf(RegraNegocioException.class);
    }

    @Test
    void naoCadastraCodigoRepetido() {
        when(cupons.existsByCodigo("DESCONTO5")).thenReturn(true);

        assertThatThrownBy(() -> service.cadastrar(new NovoCupom("desconto5", TipoCupom.VALOR_FIXO,
                dinheiro("5.00"), null, dinheiro("20.00"), VALIDADE, 200)))
                .isInstanceOf(RecursoDuplicadoException.class);
    }

    @Test
    void buscaPorCodigoIgnoraMaiusculasEMinusculas() {
        when(cupons.findByCodigo("BEMVINDO10")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.buscarPorCodigo("bemvindo10"))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Cupom BEMVINDO10 não encontrado.");
    }
}
