package br.pucminas.volta.compras.dominio;

import br.pucminas.volta.eventos.compras.CompraCancelada;
import br.pucminas.volta.eventos.compras.CompraConfirmada;
import br.pucminas.volta.eventos.compras.CompraRegistrada;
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
 * A purchase reported by a store (section 14.1). Each transition returns the event that announces it; a notice
 * repeated by the store returns nothing, and a decision in the other direction is refused (RN02).
 */
@Entity
@Table(name = "compra")
public class Compra {

    @Id
    private UUID id;
    @Column(name = "loja_id")
    private UUID lojaId;
    @Column(name = "pedido_loja")
    private String pedidoLoja;
    @Column(name = "usuario_id")
    private UUID usuarioId;
    private BigDecimal valor;
    @Enumerated(EnumType.STRING)
    private StatusCompra status;
    @Column(name = "comprada_em")
    private Instant compradaEm;
    @Column(name = "decidida_em")
    private Instant decididaEm;
    @Column(name = "motivo_cancelamento")
    private String motivoCancelamento;
    /** Every event of this purchase, and every reaction to them, shares this id (section 8.3). */
    @Column(name = "correlacao_id")
    private UUID correlacaoId;
    @Version
    private long versao;

    protected Compra() {
    }

    private Compra(LojaParceira loja, String pedidoLoja, UUID usuarioId, BigDecimal valor, Instant compradaEm) {
        this.id = UUID.randomUUID();
        this.lojaId = loja.id();
        this.pedidoLoja = pedidoLoja;
        this.usuarioId = usuarioId;
        this.valor = valor;
        this.status = StatusCompra.REGISTRADA;
        this.compradaEm = compradaEm;
        this.correlacaoId = UUID.randomUUID();
    }

    public static Compra registrar(LojaParceira loja, String pedidoLoja, UUID usuarioId, BigDecimal valor,
                                   Instant compradaEm) {
        return new Compra(loja, pedidoLoja, usuarioId, valor, compradaEm);
    }

    /** The registered fact carries the store terms of that moment, so later changes to the store do not matter. */
    public CompraRegistrada registrada(LojaParceira loja) {
        return new CompraRegistrada(id, usuarioId, lojaId, pedidoLoja, valor, loja.percentual(), loja.teto(), compradaEm);
    }

    public Optional<CompraConfirmada> confirmar(Instant agora, boolean automatica) {
        if (status == StatusCompra.CONFIRMADA) {
            return Optional.empty();
        }
        exigirRegistrada("confirmar");
        status = StatusCompra.CONFIRMADA;
        decididaEm = agora;
        return Optional.of(new CompraConfirmada(id, usuarioId, valor, agora, automatica));
    }

    public Optional<CompraCancelada> cancelar(String motivo, Instant agora) {
        if (status == StatusCompra.CANCELADA) {
            return Optional.empty();
        }
        exigirRegistrada("cancelar");
        status = StatusCompra.CANCELADA;
        decididaEm = agora;
        motivoCancelamento = motivo;
        return Optional.of(new CompraCancelada(id, usuarioId, motivo));
    }

    private void exigirRegistrada(String acao) {
        if (status != StatusCompra.REGISTRADA) {
            throw new TransicaoInvalidaException(
                    "Não é possível " + acao + " a compra " + pedidoLoja + ": ela já está " + status + ".");
        }
    }

    public UUID id() {
        return id;
    }

    public UUID lojaId() {
        return lojaId;
    }

    public String pedidoLoja() {
        return pedidoLoja;
    }

    public UUID usuarioId() {
        return usuarioId;
    }

    public BigDecimal valor() {
        return valor;
    }

    public StatusCompra status() {
        return status;
    }

    public Instant compradaEm() {
        return compradaEm;
    }

    public Instant decididaEm() {
        return decididaEm;
    }

    public UUID correlacaoId() {
        return correlacaoId;
    }
}
