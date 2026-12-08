package br.pucminas.volta.cashback.dominio;

import br.pucminas.volta.eventos.Evento;
import br.pucminas.volta.eventos.antifraude.Resultado;
import br.pucminas.volta.eventos.cashback.CashbackEstornado;
import br.pucminas.volta.eventos.cashback.CashbackLiberado;
import br.pucminas.volta.eventos.cashback.CashbackRetido;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Section 14.2 without Spring: every arrow of the state diagram, in both arrival orders. */
class CreditoCashbackTest {

    private static final Instant AGORA = Instant.parse("2026-12-05T13:10:00Z");

    @Test
    void nasceePendenteComOValorCalculado() {
        CreditoCashback credito = novo();

        assertThat(credito.status()).isEqualTo(StatusCashback.PENDENTE);
        assertThat(credito.pendenteCriado().valor()).isEqualByComparingTo("23.99");
    }

    @Test
    void aprovadaDepoisConfirmadaLibera() {
        CreditoCashback credito = novo();

        assertThat(credito.registrarAvaliacao(Resultado.APROVADA, AGORA)).as("só anota a avaliação").isEmpty();
        assertThat(credito.status()).isEqualTo(StatusCashback.PENDENTE);
        assertThat(credito.confirmarCompra(AGORA)).get().isInstanceOf(CashbackLiberado.class);
        assertThat(credito.status()).isEqualTo(StatusCashback.LIBERADO);
    }

    @Test
    void confirmadaAntesDaAvaliacaoAguardaOAntifraudeEDepoisLibera() {
        CreditoCashback credito = novo();

        assertThat(credito.confirmarCompra(AGORA)).isEmpty();
        assertThat(credito.status()).isEqualTo(StatusCashback.AGUARDANDO_ANTIFRAUDE);
        assertThat(credito.registrarAvaliacao(Resultado.APROVADA, AGORA)).get().isInstanceOf(CashbackLiberado.class);
        assertThat(credito.status()).isEqualTo(StatusCashback.LIBERADO);
    }

    @Test
    void aguardandoAntifraudeESuspeitaFicaRetido() {
        CreditoCashback credito = novo();
        credito.confirmarCompra(AGORA);

        assertThat(credito.registrarAvaliacao(Resultado.SUSPEITA, AGORA)).get().isInstanceOf(CashbackRetido.class);
    }

    @Test
    void suspeitaRetemEAnaliseReprovadaEstorna() {
        CreditoCashback credito = novo();

        assertThat(credito.registrarAvaliacao(Resultado.SUSPEITA, AGORA)).get().isInstanceOf(CashbackRetido.class);
        assertThat(credito.concluirAnalise(false, AGORA)).get().isInstanceOf(CashbackEstornado.class);
        assertThat(credito.status()).isEqualTo(StatusCashback.ESTORNADO);
    }

    @Test
    void retidoAprovadoAntesDaConfirmacaoVoltaParaPendenteEDepoisLibera() {
        CreditoCashback credito = novo();
        credito.registrarAvaliacao(Resultado.SUSPEITA, AGORA);

        assertThat(credito.concluirAnalise(true, AGORA)).isEmpty();
        assertThat(credito.status()).isEqualTo(StatusCashback.PENDENTE);
        assertThat(credito.confirmarCompra(AGORA)).get().isInstanceOf(CashbackLiberado.class);
    }

    @Test
    void retidoComCompraJaConfirmadaEAprovadoLibera() {
        CreditoCashback credito = novo();
        credito.registrarAvaliacao(Resultado.SUSPEITA, AGORA);
        assertThat(credito.confirmarCompra(AGORA)).isEmpty();
        assertThat(credito.status()).isEqualTo(StatusCashback.RETIDO);

        assertThat(credito.concluirAnalise(true, AGORA)).get().isInstanceOf(CashbackLiberado.class);
    }

    @Test
    void cancelamentoEstornaPendenteRetidoOuAguardando() {
        CreditoCashback pendente = novo();
        CreditoCashback retido = novo();
        retido.registrarAvaliacao(Resultado.SUSPEITA, AGORA);
        CreditoCashback aguardando = novo();
        aguardando.confirmarCompra(AGORA);

        for (CreditoCashback credito : new CreditoCashback[]{pendente, retido, aguardando}) {
            Optional<Evento> evento = credito.cancelarCompra(AGORA);
            assertThat(evento).get().isInstanceOf(CashbackEstornado.class);
            assertThat(credito.status()).isEqualTo(StatusCashback.ESTORNADO);
        }
    }

    @Test
    void estadosFinaisNaoMudamMais() {
        CreditoCashback liberado = novo();
        liberado.registrarAvaliacao(Resultado.APROVADA, AGORA);
        liberado.confirmarCompra(AGORA);
        CreditoCashback estornado = novo();
        estornado.cancelarCompra(AGORA);

        assertThat(liberado.cancelarCompra(AGORA)).isEmpty();
        assertThat(liberado.registrarAvaliacao(Resultado.SUSPEITA, AGORA)).isEmpty();
        assertThat(estornado.registrarAvaliacao(Resultado.APROVADA, AGORA)).isEmpty();
        assertThat(estornado.concluirAnalise(true, AGORA)).isEmpty();
        assertThat(liberado.status()).isEqualTo(StatusCashback.LIBERADO);
        assertThat(estornado.status()).isEqualTo(StatusCashback.ESTORNADO);
    }

    private static CreditoCashback novo() {
        return CreditoCashback.criar(UUID.randomUUID(), UUID.randomUUID(), new BigDecimal("399.90"),
                new BigDecimal("6.00"), new BigDecimal("40.00"), new BigDecimal("1.00"), AGORA);
    }
}
