package br.pucminas.volta.notificacoes.dominio;

import br.pucminas.volta.eventos.antifraude.CompraAvaliada;
import br.pucminas.volta.eventos.antifraude.Resultado;
import br.pucminas.volta.eventos.cashback.CashbackLiberado;
import br.pucminas.volta.eventos.carteira.SaldoAtualizado;
import br.pucminas.volta.eventos.carteira.SaquePago;
import br.pucminas.volta.eventos.engajamento.BonusIndicacaoConcedido;
import br.pucminas.volta.eventos.engajamento.Nivel;
import br.pucminas.volta.eventos.engajamento.NivelAlterado;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The messages of section 16.4. */
class RedacaoTest {

    private static final UUID JULIA = UUID.randomUUID();
    private static final UUID RAFAEL = UUID.randomUUID();

    @Test
    void mensagensDoDiaCincoDeDezembro() {
        assertThat(texto(new CashbackLiberado(UUID.randomUUID(), UUID.randomUUID(), JULIA, new BigDecimal("23.99"))))
                .isEqualTo("Seu cashback de R$ 23,99 foi liberado.");
        assertThat(texto(new NivelAlterado(JULIA, Nivel.BRONZE, Nivel.PRATA, new BigDecimal("1.1"),
                new BigDecimal("399.90")))).isEqualTo("Você subiu para Prata!");

        List<Mensagem> bonus = Redacao.mensagens(new BonusIndicacaoConcedido(RAFAEL, JULIA, new BigDecimal("10.00"),
                new BigDecimal("5.00"), UUID.randomUUID()));

        assertThat(bonus).extracting(Mensagem::usuarioId).containsExactly(RAFAEL, JULIA);
        assertThat(bonus.get(1).texto()).isEqualTo("Bônus de indicação: R$ 5,00");
    }

    @Test
    void soOSaqueEUrgente() {
        assertThat(Redacao.mensagens(new SaquePago(UUID.randomUUID(), JULIA, new BigDecimal("1234.50"))))
                .singleElement()
                .satisfies(m -> {
                    assertThat(m.urgente()).isTrue();
                    assertThat(m.texto()).contains("R$ 1.234,50");
                });
    }

    @Test
    void fatosInternosNaoViramMensagem() {
        assertThat(Redacao.mensagens(new SaldoAtualizado(JULIA, BigDecimal.ONE, BigDecimal.ZERO, 3))).isEmpty();
        assertThat(Redacao.mensagens(new CompraAvaliada(UUID.randomUUID(), JULIA, Resultado.APROVADA, List.of())))
                .isEmpty();
    }

    private static String texto(br.pucminas.volta.eventos.Evento evento) {
        return Redacao.mensagens(evento).getFirst().texto();
    }
}
