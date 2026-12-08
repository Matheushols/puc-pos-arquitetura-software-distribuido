package br.pucminas.pulso.aulas.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** A student's place in a class: confirmed, or in the waiting list (section 13.3). */
@Entity
@Table(schema = "aulas", name = "reserva")
public class Reserva {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "aula_id", nullable = false)
    private Long aulaId;

    @Column(name = "aluno_id", nullable = false)
    private Long alunoId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusReserva status;

    @Column(name = "posicao_fila")
    private Integer posicaoFila;

    @Column(name = "criada_em", nullable = false)
    private Instant criadaEm;

    @Column(name = "cancelada_em")
    private Instant canceladaEm;

    @Column(name = "falta_em")
    private Instant faltaEm;

    protected Reserva() {
    }

    public static Reserva confirmada(Long aulaId, Long alunoId, Instant agora) {
        return nova(aulaId, alunoId, agora, StatusReserva.CONFIRMADA, null);
    }

    public static Reserva naFila(Long aulaId, Long alunoId, Instant agora, int posicao) {
        return nova(aulaId, alunoId, agora, StatusReserva.EM_FILA, posicao);
    }

    private static Reserva nova(Long aulaId, Long alunoId, Instant agora, StatusReserva status, Integer posicao) {
        Reserva reserva = new Reserva();
        reserva.aulaId = aulaId;
        reserva.alunoId = alunoId;
        reserva.criadaEm = agora;
        reserva.status = status;
        reserva.posicaoFila = posicao;
        return reserva;
    }

    /** A cancelled reservation can be made again: the row is reused, since there is one per student and class. */
    public void reativar(StatusReserva novoStatus, Integer posicao, Instant agora) {
        this.status = novoStatus;
        this.posicaoFila = posicao;
        this.criadaEm = agora;
        this.canceladaEm = null;
    }

    public void cancelar(Instant agora, boolean contaFalta) {
        this.status = contaFalta ? StatusReserva.CANCELADA_TARDE : StatusReserva.CANCELADA;
        this.posicaoFila = null;
        this.canceladaEm = agora;
        this.faltaEm = contaFalta ? agora : null;
    }

    public void promover() {
        this.status = StatusReserva.CONFIRMADA;
        this.posicaoFila = null;
    }

    public void moverParaPosicao(int posicao) {
        this.posicaoFila = posicao;
    }

    public void registrarPresenca() {
        this.status = StatusReserva.PRESENTE;
    }

    public void registrarFalta(Instant fimDaAula) {
        this.status = StatusReserva.FALTA;
        this.faltaEm = fimDaAula;
    }

    public void expirar() {
        this.status = StatusReserva.EXPIRADA;
        this.posicaoFila = null;
    }

    public boolean ativa() {
        return status == StatusReserva.CONFIRMADA || status == StatusReserva.EM_FILA;
    }

    public boolean confirmada() {
        return status == StatusReserva.CONFIRMADA;
    }

    public boolean naFila() {
        return status == StatusReserva.EM_FILA;
    }

    public Long getId() {
        return id;
    }

    public Long getAulaId() {
        return aulaId;
    }

    public Long getAlunoId() {
        return alunoId;
    }

    public StatusReserva getStatus() {
        return status;
    }

    public Integer getPosicaoFila() {
        return posicaoFila;
    }

    public Instant getCriadaEm() {
        return criadaEm;
    }

    public Instant getCanceladaEm() {
        return canceladaEm;
    }

    public Instant getFaltaEm() {
        return faltaEm;
    }
}
