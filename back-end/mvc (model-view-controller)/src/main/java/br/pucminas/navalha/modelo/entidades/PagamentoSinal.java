package br.pucminas.navalha.modelo.entidades;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** RF08: the simulated PIX charge of a deposit. */
@Entity
public class PagamentoSinal {

    public enum Status { PENDENTE, PAGO }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    private Agendamento agendamento;

    private BigDecimal valor;
    private String idPix;

    @Enumerated(EnumType.STRING)
    private Status status;

    private Instant pagoEm;

    protected PagamentoSinal() {
    }

    public PagamentoSinal(Agendamento agendamento) {
        this.agendamento = agendamento;
        this.valor = agendamento.getSinal();
        this.idPix = "pix-" + UUID.randomUUID();
        this.status = Status.PENDENTE;
    }

    public boolean estaPago() {
        return status == Status.PAGO;
    }

    public boolean confereValor(BigDecimal valorPago) {
        return valor.compareTo(valorPago) == 0;
    }

    public void registrarPagamento(Instant agora) {
        this.status = Status.PAGO;
        this.pagoEm = agora;
    }

    public Agendamento getAgendamento() {
        return agendamento;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public String getIdPix() {
        return idPix;
    }

    public Status getStatus() {
        return status;
    }

    public Instant getPagoEm() {
        return pagoEm;
    }
}
