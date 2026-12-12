package br.pucminas.trilha.assinaturas.dominio;

import br.pucminas.trilha.plataforma.erros.ConflitoException;
import br.pucminas.trilha.plataforma.erros.RegraVioladaException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * The monthly plan (section 15.1). RN03: R$ 49,90, renewed on the same day of the month. RN06: a refused renewal is
 * retried 1, 3 and 5 days after the due date; after the third refusal the subscription is suspended.
 */
public final class Assinatura {

    public static final BigDecimal VALOR_MENSAL = new BigDecimal("49.90");
    /** Days after the due date of each new attempt (RN06: 3 attempts in 5 days). */
    static final List<Integer> DIAS_DAS_NOVAS_TENTATIVAS = List.of(1, 3, 5);

    private final UUID id;
    private final String alunoId;
    private final BigDecimal valor;
    private LocalDate inicio;
    private LocalDate proximaCobranca;
    private LocalDate proximaTentativa;
    private int tentativas;
    private StatusAssinatura status;
    private final Instant criadaEm;

    public Assinatura(UUID id, String alunoId, BigDecimal valor, LocalDate inicio, LocalDate proximaCobranca,
                      LocalDate proximaTentativa, int tentativas, StatusAssinatura status, Instant criadaEm) {
        this.id = id;
        this.alunoId = alunoId;
        this.valor = valor;
        this.inicio = inicio;
        this.proximaCobranca = proximaCobranca;
        this.proximaTentativa = proximaTentativa;
        this.tentativas = tentativas;
        this.status = status;
        this.criadaEm = criadaEm;
    }

    public static Assinatura nova(String alunoId, Instant agora) {
        return new Assinatura(UUID.randomUUID(), alunoId, VALOR_MENSAL, null, null, null, 0,
                StatusAssinatura.PENDENTE, agora);
    }

    /** The first charge was approved: the plan starts today and renews on this day every month. */
    public void ativar(LocalDate hoje) {
        exigir(StatusAssinatura.PENDENTE);
        status = StatusAssinatura.ATIVA;
        inicio = hoje;
        proximaCobranca = hoje.plusMonths(1);
    }

    public void recusarPrimeiraCobranca() {
        exigir(StatusAssinatura.PENDENTE);
        status = StatusAssinatura.RECUSADA;
    }

    /** A renewal (or one of its new attempts) was approved: back to active, next charge on the same day next month. */
    public void renovar() {
        if (status != StatusAssinatura.ATIVA && status != StatusAssinatura.EM_ATRASO) {
            throw new ConflitoException("Assinatura " + status + " não é renovada.");
        }
        status = StatusAssinatura.ATIVA;
        proximaCobranca = proximaCobranca.plusMonths(1);
        proximaTentativa = null;
        tentativas = 0;
    }

    /** RN06. @return true if this refusal suspended the subscription */
    public boolean recusarRenovacao() {
        if (status == StatusAssinatura.ATIVA) {
            status = StatusAssinatura.EM_ATRASO;
            tentativas = 0;
        } else if (status == StatusAssinatura.EM_ATRASO) {
            tentativas++;
        } else {
            throw new ConflitoException("Assinatura " + status + " não está em renovação.");
        }
        if (tentativas >= DIAS_DAS_NOVAS_TENTATIVAS.size()) {
            status = StatusAssinatura.SUSPENSA;
            proximaTentativa = null;
            return true;
        }
        proximaTentativa = proximaCobranca.plusDays(DIAS_DAS_NOVAS_TENTATIVAS.get(tentativas));
        return false;
    }

    /** The student updated the card and paid: a new period starts today. */
    public void reativar(LocalDate hoje) {
        exigir(StatusAssinatura.SUSPENSA);
        status = StatusAssinatura.ATIVA;
        proximaCobranca = hoje.plusMonths(1);
        tentativas = 0;
    }

    public void exigirSuspensa() {
        exigir(StatusAssinatura.SUSPENSA);
    }

    /** Access goes on until the end of the paid period. */
    public void cancelar() {
        if (status != StatusAssinatura.ATIVA && status != StatusAssinatura.EM_ATRASO) {
            throw new ConflitoException("Só uma assinatura ativa pode ser cancelada.");
        }
        status = StatusAssinatura.CANCELADA;
        proximaTentativa = null;
    }

    /** @return true if the paid period of a cancelled subscription ended today */
    public boolean encerrarSeVencida(LocalDate hoje) {
        if (status == StatusAssinatura.CANCELADA && !hoje.isBefore(proximaCobranca)) {
            status = StatusAssinatura.ENCERRADA;
            return true;
        }
        return false;
    }

    /** RN05: full refund within 7 calendar days of the contract, which is only the first period. */
    public void reembolsar(LocalDate hoje) {
        if (status != StatusAssinatura.ATIVA || !proximaCobranca.equals(inicio.plusMonths(1))) {
            throw new RegraVioladaException("Só a primeira contratação de uma assinatura ativa pode ser reembolsada.");
        }
        PrazoDeArrependimento.exigir(inicio, hoje);
        status = StatusAssinatura.REEMBOLSADA;
    }

    public boolean daAcesso(LocalDate hoje) {
        return switch (status) {
            case ATIVA, EM_ATRASO -> true;
            case CANCELADA -> hoje.isBefore(proximaCobranca);
            default -> false;
        };
    }

    /** Whether a renewal charge (or a new attempt) is due today. */
    public boolean cobrancaVencida(LocalDate hoje) {
        return switch (status) {
            case ATIVA -> !hoje.isBefore(proximaCobranca);
            case EM_ATRASO -> proximaTentativa != null && !hoje.isBefore(proximaTentativa);
            default -> false;
        };
    }

    private void exigir(StatusAssinatura esperado) {
        if (status != esperado) {
            throw new ConflitoException("A assinatura está " + status + ", não " + esperado + ".");
        }
    }

    public UUID id() {
        return id;
    }

    public String alunoId() {
        return alunoId;
    }

    public BigDecimal valor() {
        return valor;
    }

    public LocalDate inicio() {
        return inicio;
    }

    public LocalDate proximaCobranca() {
        return proximaCobranca;
    }

    public LocalDate proximaTentativa() {
        return proximaTentativa;
    }

    public int tentativas() {
        return tentativas;
    }

    public StatusAssinatura status() {
        return status;
    }

    public Instant criadaEm() {
        return criadaEm;
    }
}
