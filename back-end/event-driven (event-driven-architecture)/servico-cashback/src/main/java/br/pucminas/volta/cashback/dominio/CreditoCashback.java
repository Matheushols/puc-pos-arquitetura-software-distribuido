package br.pucminas.volta.cashback.dominio;

import br.pucminas.volta.eventos.Evento;
import br.pucminas.volta.eventos.antifraude.Resultado;
import br.pucminas.volta.eventos.cashback.CashbackEstornado;
import br.pucminas.volta.eventos.cashback.CashbackLiberado;
import br.pucminas.volta.eventos.cashback.CashbackPendenteCriado;
import br.pucminas.volta.eventos.cashback.CashbackRetido;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * The cashback of one purchase and its state machine (section 14.2, RN06, RN07). Every method receives a fact and
 * returns the event to publish when the state changed; a fact that changes nothing returns empty.
 * The order between the {@code compras} and {@code antifraude} topics is not guaranteed, so the credit remembers
 * both the evaluation and whether the purchase was already confirmed.
 */
@Entity
@Table(name = "credito_cashback")
public class CreditoCashback {

    @Id
    private UUID id;
    @Column(name = "compra_id")
    private UUID compraId;
    @Column(name = "usuario_id")
    private UUID usuarioId;
    @Column(name = "valor_compra")
    private BigDecimal valorCompra;
    private BigDecimal percentual;
    private BigDecimal teto;
    private BigDecimal multiplicador;
    private BigDecimal valor;
    @Enumerated(EnumType.STRING)
    private StatusCashback status;
    @Enumerated(EnumType.STRING)
    private Resultado avaliacao;
    @Column(name = "compra_confirmada")
    private boolean compraConfirmada;
    @Column(name = "criado_em")
    private Instant criadoEm;
    @Column(name = "atualizado_em")
    private Instant atualizadoEm;
    @Version
    private long versao;

    protected CreditoCashback() {
    }

    private CreditoCashback(UUID compraId, UUID usuarioId, BigDecimal valorCompra, BigDecimal percentual,
                            BigDecimal teto, BigDecimal multiplicador, Instant agora) {
        this.id = UUID.randomUUID();
        this.compraId = compraId;
        this.usuarioId = usuarioId;
        this.valorCompra = valorCompra;
        this.percentual = percentual;
        this.teto = teto;
        this.multiplicador = multiplicador;
        this.valor = CalculadoraCashback.calcular(valorCompra, percentual, multiplicador, teto);
        this.status = StatusCashback.PENDENTE;
        this.criadoEm = agora;
        this.atualizadoEm = agora;
    }

    /** RN05: the multiplier is the level of the user when the purchase is registered, and it never changes after. */
    public static CreditoCashback criar(UUID compraId, UUID usuarioId, BigDecimal valorCompra, BigDecimal percentual,
                                        BigDecimal teto, BigDecimal multiplicador, Instant agora) {
        return new CreditoCashback(compraId, usuarioId, valorCompra, percentual, teto, multiplicador, agora);
    }

    public CashbackPendenteCriado pendenteCriado() {
        return new CashbackPendenteCriado(id, compraId, usuarioId, valor);
    }

    /** {@code CompraAvaliada}: APROVADA only releases a credit already waiting for it; SUSPEITA holds it. */
    public Optional<Evento> registrarAvaliacao(Resultado resultado, Instant agora) {
        if (status == StatusCashback.LIBERADO || status == StatusCashback.ESTORNADO) {
            return Optional.empty();
        }
        avaliacao = resultado;
        if (resultado == Resultado.SUSPEITA && (status == StatusCashback.PENDENTE
                || status == StatusCashback.AGUARDANDO_ANTIFRAUDE)) {
            return mudar(StatusCashback.RETIDO, agora);
        }
        if (resultado == Resultado.APROVADA && status == StatusCashback.AGUARDANDO_ANTIFRAUDE) {
            return mudar(StatusCashback.LIBERADO, agora);
        }
        return Optional.empty();
    }

    /** {@code CompraConfirmada}: released if already approved; otherwise it waits for the evaluation (RN07). */
    public Optional<Evento> confirmarCompra(Instant agora) {
        compraConfirmada = true;
        if (status != StatusCashback.PENDENTE) {
            return Optional.empty();
        }
        if (avaliacao == Resultado.APROVADA) {
            return mudar(StatusCashback.LIBERADO, agora);
        }
        status = StatusCashback.AGUARDANDO_ANTIFRAUDE;
        atualizadoEm = agora;
        return Optional.empty();
    }

    /** {@code CompraCancelada}: anything not yet released is reversed. */
    public Optional<Evento> cancelarCompra(Instant agora) {
        if (status == StatusCashback.LIBERADO || status == StatusCashback.ESTORNADO) {
            return Optional.empty();
        }
        return mudar(StatusCashback.ESTORNADO, agora);
    }

    /** {@code AnaliseConcluida}: a held credit goes back to the normal flow, or is reversed (RN09). */
    public Optional<Evento> concluirAnalise(boolean aprovada, Instant agora) {
        if (status != StatusCashback.RETIDO) {
            return Optional.empty();
        }
        if (!aprovada) {
            return mudar(StatusCashback.ESTORNADO, agora);
        }
        avaliacao = Resultado.APROVADA;
        if (compraConfirmada) {
            return mudar(StatusCashback.LIBERADO, agora);
        }
        status = StatusCashback.PENDENTE;
        atualizadoEm = agora;
        return Optional.empty();
    }

    private Optional<Evento> mudar(StatusCashback novo, Instant agora) {
        status = novo;
        atualizadoEm = agora;
        return Optional.of(switch (novo) {
            case RETIDO -> new CashbackRetido(id, compraId, usuarioId, valor);
            case LIBERADO -> new CashbackLiberado(id, compraId, usuarioId, valor);
            case ESTORNADO -> new CashbackEstornado(id, compraId, usuarioId, valor);
            case PENDENTE, AGUARDANDO_ANTIFRAUDE -> throw new IllegalStateException("Sem evento para " + novo);
        });
    }

    public UUID id() {
        return id;
    }

    public UUID compraId() {
        return compraId;
    }

    public UUID usuarioId() {
        return usuarioId;
    }

    public BigDecimal valorCompra() {
        return valorCompra;
    }

    public BigDecimal multiplicador() {
        return multiplicador;
    }

    public BigDecimal valor() {
        return valor;
    }

    public StatusCashback status() {
        return status;
    }

    public Resultado avaliacao() {
        return avaliacao;
    }

    public boolean compraConfirmada() {
        return compraConfirmada;
    }

    public Instant criadoEm() {
        return criadoEm;
    }

    public Instant atualizadoEm() {
        return atualizadoEm;
    }
}
