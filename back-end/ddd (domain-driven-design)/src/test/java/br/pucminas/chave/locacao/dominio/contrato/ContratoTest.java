package br.pucminas.chave.locacao.dominio.contrato;

import br.pucminas.chave.Pessoas;
import br.pucminas.chave.comum.AcessoNegado;
import br.pucminas.chave.comum.Dinheiro;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static br.pucminas.chave.locacao.dominio.contrato.ContratoDeExemplo.umContrato;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ContratoTest {

    private static final LocalDate DEVOLUCAO = LocalDate.of(2028, 7, 15);
    private static final LocalDate AVISO = LocalDate.of(2028, 6, 10);

    private Contrato contratoDaCarla() {
        return umContrato().vigencia(LocalDate.of(2027, 1, 15), LocalDate.of(2029, 7, 14))
                .aluguel("2800.00").multaDeAlugueis(3).vigente().build();
    }

    private Contrato reajustadoEm2028() {
        Contrato contrato = contratoDaCarla();
        contrato.reajustar(LocalDate.of(2028, 1, 15), PercentualAcumulado.de("4.50"));
        return contrato;
    }

    @Test
    void assinaturaDasDuasPartesDeixaVigenteEPublicaOEvento() {
        Contrato contrato = umContrato().build();
        Instant agora = Instant.parse("2027-01-12T13:00:00Z");

        assertThat(contrato.registrarAssinatura(Signatario.PROPRIETARIO, agora)).isEmpty();
        var assinado = contrato.registrarAssinatura(Signatario.INQUILINO, agora);

        assertThat(contrato.status()).isEqualTo(StatusContrato.VIGENTE);
        assertThat(assinado).hasValueSatisfying(evento -> {
            assertThat(evento.aluguel()).isEqualTo(Dinheiro.de("2800.00"));
            assertThat(evento.caucao()).isEqualTo(Dinheiro.de("5600.00"));
            assertThat(evento.garantia()).isEqualTo("CAUCAO");
        });
        assertThat(contrato.registrarAssinatura(Signatario.INQUILINO, agora)).isEmpty();
    }

    @Test
    void semFiancaNaoHaAssinaturaDeFiador() {
        assertThatThrownBy(() -> umContrato().build().registrarAssinatura(Signatario.FIADOR, Instant.now()))
                .isInstanceOf(SignatarioDesconhecido.class);
    }

    @Test
    void t07ReajusteUmDiaAntesDeCompletarUmAnoEhRecusado() {
        assertThatThrownBy(() -> contratoDaCarla().reajustar(LocalDate.of(2028, 1, 14), PercentualAcumulado.de("4.50")))
                .isInstanceOf(ReajusteAntesDeUmAno.class);
    }

    @Test
    void t08ReajusteDoExemploLevaA2926() {
        Contrato contrato = contratoDaCarla();

        var reajustado = contrato.reajustar(LocalDate.of(2028, 1, 15), PercentualAcumulado.de("4.50"));

        assertThat(reajustado.novoValor()).isEqualTo(Dinheiro.de("2926.00"));
        assertThat(contrato.aluguelVigente()).isEqualTo(Dinheiro.de("2926.00"));
        assertThat(contrato.reajustes().getFirst().valorAnterior()).isEqualTo(Dinheiro.de("2800.00"));
    }

    @Test
    void t09SegundoReajusteParteDoValorJaReajustado() {
        Contrato contrato = reajustadoEm2028();

        assertThatThrownBy(() -> contrato.reajustar(LocalDate.of(2029, 1, 14), PercentualAcumulado.de("4.00")))
                .isInstanceOf(ReajusteAntesDeUmAno.class);
        var segundo = contrato.reajustar(LocalDate.of(2029, 1, 15), PercentualAcumulado.de("4.00"));

        assertThat(segundo.valorAnterior()).isEqualTo(Dinheiro.de("2926.00"));
        assertThat(segundo.novoValor()).isEqualTo(Dinheiro.de("3043.04"));
        assertThat(contrato.proximoAniversario()).isEqualTo(LocalDate.of(2030, 1, 15));
    }

    @Test
    void t13MultaProporcionalAosDozeDeTrintaMeses() {
        Dinheiro multa = reajustadoEm2028().calcularMultaRescisoria(DEVOLUCAO, MotivoRescisao.OUTRO, AVISO);

        assertThat(multa).isEqualTo(Dinheiro.de("3511.20"));
    }

    @Test
    void t14TransferenciaComTrintaDiasDeAvisoDispensaAMulta() {
        Dinheiro multa = reajustadoEm2028().calcularMultaRescisoria(DEVOLUCAO,
                MotivoRescisao.TRANSFERENCIA_PELO_EMPREGADOR, DEVOLUCAO.minusDays(30));

        assertThat(multa).isEqualTo(Dinheiro.ZERO);
    }

    @Test
    void t15TransferenciaComVinteDiasDeAvisoNaoDispensa() {
        assertThatThrownBy(() -> reajustadoEm2028().calcularMultaRescisoria(DEVOLUCAO,
                MotivoRescisao.TRANSFERENCIA_PELO_EMPREGADOR, DEVOLUCAO.minusDays(20)))
                .isInstanceOf(AvisoInsuficienteParaDispensa.class);
    }

    @Test
    void rescisaoPassaParaEmRescisaoComAMultaCalculada() {
        Contrato contrato = reajustadoEm2028();

        var solicitada = contrato.solicitarRescisao(DEVOLUCAO, MotivoRescisao.OUTRO, AVISO, Instant.now());

        assertThat(contrato.status()).isEqualTo(StatusContrato.EM_RESCISAO);
        assertThat(solicitada.multa()).isEqualTo(Dinheiro.de("3511.20"));
        assertThatThrownBy(() -> contrato.reajustar(LocalDate.of(2029, 1, 15), PercentualAcumulado.de("4.00")))
                .isInstanceOf(ContratoNaoVigente.class);
    }

    @Test
    void devolucaoDepoisDoFimNaoEhRescisao() {
        assertThatThrownBy(() -> contratoDaCarla().calcularMultaRescisoria(LocalDate.of(2029, 7, 15),
                MotivoRescisao.OUTRO, AVISO)).isInstanceOf(DevolucaoForaDaVigencia.class);
    }

    @Test
    void fimDoPrazoEhAnunciadoTrintaDiasAntes() {
        Contrato contrato = contratoDaCarla();

        assertThat(contrato.iniciarEncerramentoSeNoFimDoPrazo(LocalDate.of(2029, 6, 13))).isEmpty();
        var fim = contrato.iniciarEncerramentoSeNoFimDoPrazo(LocalDate.of(2029, 6, 14));

        assertThat(fim).hasValueSatisfying(e -> assertThat(e.devolucao()).isEqualTo(LocalDate.of(2029, 7, 15)));
        assertThat(contrato.status()).isEqualTo(StatusContrato.EM_ENCERRAMENTO);
    }

    @Test
    void encerraSoDepoisDaSaidaEUmaVezSo() {
        Contrato contrato = reajustadoEm2028();
        assertThatThrownBy(() -> contrato.encerrar(DEVOLUCAO)).isInstanceOf(ContratoNaoVigente.class);
        contrato.solicitarRescisao(DEVOLUCAO, MotivoRescisao.OUTRO, AVISO, Instant.now());

        assertThat(contrato.encerrar(DEVOLUCAO)).isPresent();
        assertThat(contrato.encerrar(DEVOLUCAO)).isEmpty();
    }

    @Test
    void soAsPartesAcessam() {
        assertThatThrownBy(() -> contratoDaCarla().exigirParte(Pessoas.BRUNO)).isInstanceOf(AcessoNegado.class);
    }

    @Test
    void contratoSemAssinaturaEhCanceladoDepoisDeSeteDias() {
        Contrato contrato = umContrato().build();

        assertThat(contrato.cancelarSeSemAssinaturaNoPrazo(Instant.parse("2027-01-12T12:00:00Z"))).isFalse();
        assertThat(contrato.cancelarSeSemAssinaturaNoPrazo(Instant.parse("2027-01-13T12:00:00Z"))).isTrue();
    }
}
