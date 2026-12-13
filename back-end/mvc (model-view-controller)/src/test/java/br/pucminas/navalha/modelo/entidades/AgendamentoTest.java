package br.pucminas.navalha.modelo.entidades;

import br.pucminas.navalha.modelo.valores.ResultadoCancelamento;
import br.pucminas.navalha.modelo.valores.StatusAgendamento;
import br.pucminas.navalha.modelo.excecoes.RegraNegocioException;
import br.pucminas.navalha.modelo.excecoes.TransicaoInvalidaException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AgendamentoTest {

    private static final Instant INICIO = Instant.parse("2026-12-19T15:10:00Z"); // 12:10 in Belo Horizonte
    private static final Instant CRIADO_EM = Instant.parse("2026-12-19T11:14:05Z");

    @Test
    @DisplayName("T11: cancelar 2 h e 1 min antes é grátis")
    void cancelaSemCusto() {
        Agendamento agendamento = confirmado();

        ResultadoCancelamento resultado = agendamento.cancelarPeloCliente(INICIO.minus(Duration.ofMinutes(121)));

        assertThat(resultado.gratuito()).isTrue();
        assertThat(agendamento.getStatus()).isEqualTo(StatusAgendamento.CANCELADO);
    }

    @Test
    @DisplayName("T12: cancelar 1 h 59 min antes conta como falta e retém o sinal")
    void cancelamentoTardioViraFalta() {
        Agendamento agendamento = comSinalPago(new BigDecimal("22.50"));

        ResultadoCancelamento resultado = agendamento.cancelarPeloCliente(INICIO.minus(Duration.ofMinutes(119)));

        assertThat(resultado.gratuito()).isFalse();
        assertThat(resultado.sinalRetido()).isEqualByComparingTo("22.50");
        assertThat(agendamento.getStatus()).isEqualTo(StatusAgendamento.FALTA);
    }

    @Test
    @DisplayName("T13: marcar falta 14 min depois do início é recusado; 15 min depois é aceito")
    void faltaSoDepoisDeQuinzeMinutos() {
        Agendamento agendamento = confirmado();
        Instant quatorzeMinutosDepois = INICIO.plus(Duration.ofMinutes(14));

        assertThat(agendamento.podeMarcarFalta(quatorzeMinutosDepois)).isFalse();
        assertThatThrownBy(() -> agendamento.marcarFalta(quatorzeMinutosDepois))
                .isInstanceOf(RegraNegocioException.class);

        agendamento.marcarFalta(INICIO.plus(Agendamento.TOLERANCIA_FALTA));
        assertThat(agendamento.getStatus()).isEqualTo(StatusAgendamento.FALTA);
    }

    @Test
    @DisplayName("Seção 14: o link de cancelamento é de uso único")
    void naoCancelaDuasVezes() {
        Agendamento agendamento = confirmado();
        agendamento.cancelarPeloCliente(INICIO.minus(Duration.ofHours(3)));

        assertThatThrownBy(() -> agendamento.cancelarPeloCliente(INICIO.minus(Duration.ofHours(3))))
                .isInstanceOf(TransicaoInvalidaException.class)
                .hasMessageContaining("já foi cancelado");
    }

    @Test
    @DisplayName("Seção 14: não se cancela um agendamento que já começou")
    void naoCancelaDepoisDoInicio() {
        assertThatThrownBy(() -> confirmado().cancelarPeloCliente(INICIO))
                .isInstanceOf(TransicaoInvalidaException.class);
    }

    @Test
    @DisplayName("RN10: com sinal, fica aguardando; pago, confirma; sem pagamento em 15 min, expira")
    void cicloDoSinal() {
        Agendamento pago = novo(new BigDecimal("15.00"));
        assertThat(pago.getStatus()).isEqualTo(StatusAgendamento.AGUARDANDO_SINAL);
        pago.confirmarSinal();
        assertThat(pago.getStatus()).isEqualTo(StatusAgendamento.CONFIRMADO);

        Agendamento esquecido = novo(new BigDecimal("15.00"));
        Duration prazo = Duration.ofMinutes(15);
        assertThatThrownBy(() -> esquecido.expirarSinal(CRIADO_EM.plus(Duration.ofMinutes(14)), prazo))
                .isInstanceOf(RegraNegocioException.class);
        esquecido.expirarSinal(CRIADO_EM.plus(prazo), prazo);
        assertThat(esquecido.getStatus()).isEqualTo(StatusAgendamento.EXPIRADO);
        assertThat(esquecido.getStatus().ocupaHorario()).isFalse();
    }

    @Test
    @DisplayName("Concluir só depois do início, e nunca um agendamento já concluído")
    void concluir() {
        Agendamento agendamento = confirmado();
        assertThatThrownBy(() -> agendamento.marcarConcluido(INICIO.minusSeconds(1)))
                .isInstanceOf(RegraNegocioException.class);

        agendamento.marcarConcluido(INICIO);

        assertThat(agendamento.getStatus()).isEqualTo(StatusAgendamento.CONCLUIDO);
        assertThatThrownBy(() -> agendamento.marcarFalta(INICIO.plus(Duration.ofHours(1))))
                .isInstanceOf(TransicaoInvalidaException.class);
    }

    @Test
    @DisplayName("RN11 e RN13: o preço é copiado na marcação e o sinal é abatido no salão")
    void precoCongeladoESinalAbatido() {
        Agendamento agendamento = novo(new BigDecimal("22.50"));

        assertThat(agendamento.getPreco()).isEqualByComparingTo("75.00");
        assertThat(agendamento.valorAPagarNoSalao()).isEqualByComparingTo("52.50");
        assertThat(agendamento.getFim()).isEqualTo(INICIO.plus(Duration.ofMinutes(50)));
        assertThat(agendamento.getTokenCancelamento()).hasSize(32);
    }

    private static Agendamento confirmado() {
        return novo(BigDecimal.ZERO);
    }

    private static Agendamento comSinalPago(BigDecimal sinal) {
        Agendamento agendamento = novo(sinal);
        agendamento.confirmarSinal();
        return agendamento;
    }

    private static Agendamento novo(BigDecimal sinal) {
        Salao salao = new Salao("esquina", "Barbearia Esquina", ZoneId.of("America/Sao_Paulo"), 60, 30);
        Servico corteEBarba = new Servico(salao, "Corte + barba", 50, new BigDecimal("75.00"), true);
        ReflectionTestUtils.setField(corteEBarba, "id", 3L);
        Profissional marcos = new Profissional(salao, "Marcos", new BigDecimal("40"), true, Set.of(corteEBarba));
        Cliente junior = new Cliente(salao, "Júnior", "junior@exemplo.com", "31991000099");
        return new Agendamento(marcos, corteEBarba, junior, INICIO, sinal, CRIADO_EM);
    }
}
