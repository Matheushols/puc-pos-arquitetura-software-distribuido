package br.pucminas.navalha.modelo.entidades;

import br.pucminas.navalha.modelo.valores.ResultadoCancelamento;
import br.pucminas.navalha.modelo.valores.StatusAgendamento;
import br.pucminas.navalha.modelo.excecoes.RegraNegocioException;
import br.pucminas.navalha.modelo.excecoes.TransicaoInvalidaException;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;

import static br.pucminas.navalha.modelo.valores.StatusAgendamento.AGUARDANDO_SINAL;
import static br.pucminas.navalha.modelo.valores.StatusAgendamento.CANCELADO;
import static br.pucminas.navalha.modelo.valores.StatusAgendamento.CONCLUIDO;
import static br.pucminas.navalha.modelo.valores.StatusAgendamento.CONFIRMADO;
import static br.pucminas.navalha.modelo.valores.StatusAgendamento.EXPIRADO;
import static br.pucminas.navalha.modelo.valores.StatusAgendamento.FALTA;

/**
 * A rich entity (section 7.4): it knows which state changes are valid and when it may be cancelled without cost.
 * Controllers and views never change its state directly.
 */
@Entity
public class Agendamento {

    /** RN07: free cancellation up to this long before the start. */
    public static final Duration ANTECEDENCIA_CANCELAMENTO_GRATIS = Duration.ofHours(2);
    /** RN08: a no-show can be marked from this long after the start. */
    public static final Duration TOLERANCIA_FALTA = Duration.ofMinutes(15);

    private static final SecureRandom ALEATORIO = new SecureRandom();

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Profissional profissional;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Servico servico;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Cliente cliente;

    private Instant inicio;
    private Instant fim;
    private BigDecimal preco;
    private BigDecimal sinal;

    @Enumerated(EnumType.STRING)
    private StatusAgendamento status;

    private String tokenCancelamento;
    private Instant criadoEm;
    private Instant lembreteEnviadoEm;

    @Version
    private long versao;

    protected Agendamento() {
    }

    /**
     * RN13: the service price is copied at booking time. A booking with a deposit waits for the payment (RN10).
     */
    public Agendamento(Profissional profissional, Servico servico, Cliente cliente, Instant inicio,
                       BigDecimal sinal, Instant agora) {
        this.profissional = profissional;
        this.servico = servico;
        this.cliente = cliente;
        this.inicio = inicio;
        this.fim = inicio.plus(servico.duracao());
        this.preco = servico.getPreco();
        this.sinal = sinal;
        this.status = sinal.signum() > 0 ? AGUARDANDO_SINAL : CONFIRMADO;
        this.tokenCancelamento = novoToken();
        this.criadoEm = agora;
    }

    /** Section 18: a random single-use token of 32 characters, so the link cannot be guessed. */
    private static String novoToken() {
        byte[] bytes = new byte[16];
        ALEATORIO.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    /** RN07 and RN08: free up to 2 hours before the start; after that the cancellation counts as a no-show. */
    public ResultadoCancelamento cancelarPeloCliente(Instant agora) {
        exigirStatus(CONFIRMADO, AGUARDANDO_SINAL);
        if (!agora.isBefore(inicio)) {
            throw new TransicaoInvalidaException("Este agendamento não pode mais ser cancelado.");
        }
        if (status == AGUARDANDO_SINAL || podeCancelarSemCusto(agora)) {
            this.status = CANCELADO;
            return ResultadoCancelamento.semCusto();
        }
        this.status = FALTA;
        return ResultadoCancelamento.comFalta(this.sinal);
    }

    public boolean podeCancelarSemCusto(Instant agora) {
        return agora.isBefore(inicio.minus(ANTECEDENCIA_CANCELAMENTO_GRATIS));
    }

    public boolean podeSerCancelado(Instant agora) {
        return status.ocupaHorario() && agora.isBefore(inicio);
    }

    public void marcarConcluido(Instant agora) {
        exigirStatus(CONFIRMADO);
        if (!podeConcluir(agora)) {
            throw new RegraNegocioException("O atendimento só pode ser concluído depois do início.");
        }
        this.status = CONCLUIDO;
    }

    /** RN08: a no-show only from 15 minutes after the start. */
    public void marcarFalta(Instant agora) {
        exigirStatus(CONFIRMADO);
        if (!podeMarcarFalta(agora)) {
            throw new RegraNegocioException("A falta só pode ser marcada 15 minutos depois do início.");
        }
        this.status = FALTA;
    }

    public boolean podeConcluir(Instant agora) {
        return status == CONFIRMADO && !agora.isBefore(inicio);
    }

    public boolean podeMarcarFalta(Instant agora) {
        return status == CONFIRMADO && !agora.isBefore(inicio.plus(TOLERANCIA_FALTA));
    }

    /** RN10: the deposit was paid in time; the slot it held becomes a confirmed booking. */
    public void confirmarSinal() {
        exigirStatus(AGUARDANDO_SINAL);
        this.status = CONFIRMADO;
    }

    /** RN10: without payment within the deadline the booking expires and the slot is free again. */
    public void expirarSinal(Instant agora, Duration prazo) {
        exigirStatus(AGUARDANDO_SINAL);
        if (agora.isBefore(prazoDoSinal(prazo))) {
            throw new RegraNegocioException("O prazo do sinal ainda não terminou.");
        }
        this.status = EXPIRADO;
    }

    public Instant prazoDoSinal(Duration prazo) {
        return criadoEm.plus(prazo);
    }

    public void registrarLembrete(Instant agora) {
        this.lembreteEnviadoEm = agora;
    }

    public boolean exigeSinal() {
        return sinal.signum() > 0;
    }

    /** RN11: a deposit is deducted from what the client pays at the salon. */
    public BigDecimal valorAPagarNoSalao() {
        return preco.subtract(sinal);
    }

    private void exigirStatus(StatusAgendamento... permitidos) {
        if (Arrays.stream(permitidos).noneMatch(s -> s == status)) {
            throw new TransicaoInvalidaException(mensagemDeEstado());
        }
    }

    private String mensagemDeEstado() {
        return switch (status) {
            case CANCELADO -> "Este agendamento já foi cancelado.";
            case CONCLUIDO -> "Este atendimento já foi concluído.";
            case FALTA -> "Este agendamento já foi marcado como falta.";
            case EXPIRADO -> "Este agendamento expirou porque o sinal não foi pago.";
            case AGUARDANDO_SINAL -> "Este agendamento ainda aguarda o pagamento do sinal.";
            case CONFIRMADO -> "Este agendamento está confirmado.";
        };
    }

    public Long getId() {
        return id;
    }

    public Profissional getProfissional() {
        return profissional;
    }

    public Servico getServico() {
        return servico;
    }

    public Cliente getCliente() {
        return cliente;
    }

    public Instant getInicio() {
        return inicio;
    }

    public Instant getFim() {
        return fim;
    }

    public BigDecimal getPreco() {
        return preco;
    }

    public BigDecimal getSinal() {
        return sinal;
    }

    public StatusAgendamento getStatus() {
        return status;
    }

    public String getTokenCancelamento() {
        return tokenCancelamento;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getLembreteEnviadoEm() {
        return lembreteEnviadoEm;
    }
}
