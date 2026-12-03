package br.pucminas.rango.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "pedido")
public class Pedido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cliente_id")
    private Cliente cliente;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "restaurante_id")
    private Restaurante restaurante;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusPedido status;

    @Column(name = "endereco_entrega", nullable = false, length = 300)
    private String enderecoEntrega;

    @Column(name = "distancia_km", nullable = false, precision = 6, scale = 2)
    private BigDecimal distanciaKm;

    @Embedded
    private ValoresPedido valores;

    @Column(name = "cupom_codigo", length = 30)
    private String cupomCodigo;

    @Embedded
    private PagamentoPedido pagamento;

    @Column(name = "motivo_cancelamento", length = 200)
    private String motivoCancelamento;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "entregue_em")
    private Instant entregueEm;

    @Version
    @Column(nullable = false)
    private long versao;

    // Sets (not lists) so both collections can be fetched in a single query.
    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private Set<ItemPedido> itens = new LinkedHashSet<>();

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private Set<HistoricoStatus> historico = new LinkedHashSet<>();

    protected Pedido() {
    }

    public Pedido(Cliente cliente, Restaurante restaurante, String enderecoEntrega, BigDecimal distanciaKm,
                  ValoresPedido valores, String cupomCodigo, PagamentoPedido pagamento, Instant criadoEm) {
        this.cliente = cliente;
        this.restaurante = restaurante;
        this.enderecoEntrega = enderecoEntrega;
        this.distanciaKm = distanciaKm;
        this.valores = valores;
        this.cupomCodigo = cupomCodigo;
        this.pagamento = pagamento;
        this.criadoEm = criadoEm;
    }

    public void adicionarItem(Long itemCardapioId, String nome, BigDecimal precoUnitario,
                              int quantidade, String observacao) {
        itens.add(new ItemPedido(this, itemCardapioId, nome, precoUnitario, quantidade, observacao));
    }

    /** Records the new status and its history entry. Whether the transition is allowed is decided by the caller. */
    public void mudarStatus(StatusPedido novoStatus, AtorStatus ator, Instant momento) {
        historico.add(new HistoricoStatus(this, status, novoStatus, ator, momento));
        this.status = novoStatus;
        if (novoStatus == StatusPedido.ENTREGUE) {
            this.entregueEm = momento;
        }
    }

    public void cancelar(String motivo, AtorStatus ator, Instant momento) {
        this.motivoCancelamento = motivo;
        mudarStatus(StatusPedido.CANCELADO, ator, momento);
    }

    /** Change for a cash payment, or null when no "change for" amount was given. */
    public BigDecimal troco() {
        BigDecimal trocoPara = pagamento.getTrocoPara();
        return trocoPara == null ? null : trocoPara.subtract(valores.getTotal());
    }

    public boolean temCupom() {
        return cupomCodigo != null;
    }

    public Long getId() {
        return id;
    }

    public Cliente getCliente() {
        return cliente;
    }

    public Restaurante getRestaurante() {
        return restaurante;
    }

    public StatusPedido getStatus() {
        return status;
    }

    public String getEnderecoEntrega() {
        return enderecoEntrega;
    }

    public BigDecimal getDistanciaKm() {
        return distanciaKm;
    }

    public ValoresPedido getValores() {
        return valores;
    }

    public String getCupomCodigo() {
        return cupomCodigo;
    }

    public PagamentoPedido getPagamento() {
        return pagamento;
    }

    public String getMotivoCancelamento() {
        return motivoCancelamento;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getEntregueEm() {
        return entregueEm;
    }

    public long getVersao() {
        return versao;
    }

    public Set<ItemPedido> getItens() {
        return Collections.unmodifiableSet(itens);
    }

    public Set<HistoricoStatus> getHistorico() {
        return Collections.unmodifiableSet(historico);
    }
}
