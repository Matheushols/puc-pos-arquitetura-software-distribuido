package br.pucminas.trilha.assinaturas.dominio;

import br.pucminas.trilha.plataforma.erros.RegraVioladaException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AssinaturaTest {

    private static final LocalDate DIA_10 = LocalDate.of(2026, 12, 10);

    private Assinatura ativa() {
        Assinatura assinatura = Assinatura.nova("aluno", Instant.now());
        assinatura.ativar(DIA_10);
        return assinatura;
    }

    @Test
    void renovaNoMesmoDiaDoMes() {
        Assinatura assinatura = ativa();
        assertThat(assinatura.valor()).isEqualByComparingTo(new BigDecimal("49.90"));
        assertThat(assinatura.proximaCobranca()).isEqualTo(LocalDate.of(2027, 1, 10));
        assertThat(assinatura.cobrancaVencida(LocalDate.of(2027, 1, 9))).isFalse();
        assertThat(assinatura.cobrancaVencida(LocalDate.of(2027, 1, 10))).isTrue();
        assinatura.renovar();
        assertThat(assinatura.proximaCobranca()).isEqualTo(LocalDate.of(2027, 2, 10));
    }

    @Test
    void tresNovasTentativasEmCincoDiasDepoisSuspende() {
        Assinatura assinatura = ativa();
        LocalDate vencimento = assinatura.proximaCobranca();

        assertThat(assinatura.recusarRenovacao()).isFalse();
        assertThat(assinatura.status()).isEqualTo(StatusAssinatura.EM_ATRASO);
        assertThat(assinatura.proximaTentativa()).isEqualTo(vencimento.plusDays(1));
        assertThat(assinatura.daAcesso(vencimento)).isTrue();

        assertThat(assinatura.recusarRenovacao()).isFalse();
        assertThat(assinatura.proximaTentativa()).isEqualTo(vencimento.plusDays(3));
        assertThat(assinatura.recusarRenovacao()).isFalse();
        assertThat(assinatura.proximaTentativa()).isEqualTo(vencimento.plusDays(5));

        assertThat(assinatura.recusarRenovacao()).isTrue();
        assertThat(assinatura.status()).isEqualTo(StatusAssinatura.SUSPENSA);
        assertThat(assinatura.daAcesso(vencimento.plusDays(5))).isFalse();
    }

    @Test
    void novaTentativaAprovadaVoltaAoNormal() {
        Assinatura assinatura = ativa();
        assinatura.recusarRenovacao();
        assinatura.renovar();
        assertThat(assinatura.status()).isEqualTo(StatusAssinatura.ATIVA);
        assertThat(assinatura.proximaCobranca()).isEqualTo(LocalDate.of(2027, 2, 10));
        assertThat(assinatura.tentativas()).isZero();
    }

    @Test
    void canceladaDaAcessoAteOFimDoPeriodoPago() {
        Assinatura assinatura = ativa();
        assinatura.cancelar();
        assertThat(assinatura.daAcesso(LocalDate.of(2027, 1, 9))).isTrue();
        assertThat(assinatura.encerrarSeVencida(LocalDate.of(2027, 1, 9))).isFalse();
        assertThat(assinatura.encerrarSeVencida(LocalDate.of(2027, 1, 10))).isTrue();
        assertThat(assinatura.daAcesso(LocalDate.of(2027, 1, 10))).isFalse();
    }

    @Test
    void reembolsoNoSetimoDiaENaoNoOitavo() {
        Assinatura seteDias = ativa();
        seteDias.reembolsar(DIA_10.plusDays(7));
        assertThat(seteDias.status()).isEqualTo(StatusAssinatura.REEMBOLSADA);

        assertThatThrownBy(() -> ativa().reembolsar(DIA_10.plusDays(8))).isInstanceOf(RegraVioladaException.class);
    }

    @Test
    void renovacaoNaoEReembolsavel() {
        Assinatura assinatura = ativa();
        assinatura.renovar();
        assertThatThrownBy(() -> assinatura.reembolsar(LocalDate.of(2027, 1, 11)))
                .isInstanceOf(RegraVioladaException.class);
    }

    @Test
    void compraAvulsaContaDiasDoCalendarioBrasileiro() {
        ZoneId fuso = ZoneId.of("America/Sao_Paulo");
        CompraAvulsa compra = CompraAvulsa.nova("aluno", "docker-do-zero", new BigDecimal("197.00"),
                Instant.parse("2026-12-01T02:00:00Z"));
        // 23:00 of November 30 in Brasilia: day 7 is December 7
        compra.confirmar(Instant.parse("2026-12-01T02:00:00Z"));
        assertThatThrownBy(() -> compra.reembolsar(Instant.parse("2026-12-08T12:00:00Z"), fuso))
                .isInstanceOf(RegraVioladaException.class);
        compra.reembolsar(Instant.parse("2026-12-08T02:30:00Z"), fuso);
        assertThat(compra.status()).isEqualTo(StatusCompra.REEMBOLSADA);
    }

    @Test
    void taxaDoMeioDePagamento() {
        Cobranca cobranca = new Cobranca(null, null, null, TipoCobranca.AVULSA, new BigDecimal("197.00"), "x",
                StatusCobranca.PENDENTE, Instant.now(), null);
        assertThat(cobranca.taxa()).isEqualByComparingTo("7.88");
        assertThat(cobranca.decidir(true, Instant.now())).isTrue();
        assertThat(cobranca.decidir(false, Instant.now())).isFalse();
        assertThat(cobranca.status()).isEqualTo(StatusCobranca.APROVADA);
    }
}
