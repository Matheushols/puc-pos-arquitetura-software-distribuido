package br.pucminas.pulso.financeiro.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A payment of one monthly fee, with the charges of RN18 frozen at the payment date. */
@Entity
@Table(schema = "financeiro", name = "pagamento")
public class Pagamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "mensalidade_id", nullable = false)
    private Long mensalidadeId;

    @Column(name = "pago_em", nullable = false)
    private LocalDate pagoEm;

    @Column(name = "valor_principal", nullable = false)
    private BigDecimal valorPrincipal;

    @Column(nullable = false)
    private BigDecimal multa;

    @Column(nullable = false)
    private BigDecimal juros;

    @Column(nullable = false)
    private BigDecimal total;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrigemPagamento origem;

    @Column(name = "id_externo")
    private String idExterno;

    protected Pagamento() {
    }

    public Pagamento(Long mensalidadeId, LocalDate pagoEm, Encargos encargos, OrigemPagamento origem, String idExterno) {
        this.mensalidadeId = mensalidadeId;
        this.pagoEm = pagoEm;
        this.valorPrincipal = encargos.principal();
        this.multa = encargos.multa();
        this.juros = encargos.juros();
        this.total = encargos.total();
        this.origem = origem;
        this.idExterno = idExterno;
    }

    public Long getId() {
        return id;
    }

    public Long getMensalidadeId() {
        return mensalidadeId;
    }

    public LocalDate getPagoEm() {
        return pagoEm;
    }

    public BigDecimal getValorPrincipal() {
        return valorPrincipal;
    }

    public BigDecimal getMulta() {
        return multa;
    }

    public BigDecimal getJuros() {
        return juros;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public OrigemPagamento getOrigem() {
        return origem;
    }

    public String getIdExterno() {
        return idExterno;
    }
}
