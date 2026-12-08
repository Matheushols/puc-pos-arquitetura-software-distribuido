package br.pucminas.volta.notificacoes.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notificacao")
public class Notificacao {

    @Id
    private UUID id;
    @Column(name = "usuario_id")
    private UUID usuarioId;
    @Column(name = "evento_id")
    private UUID eventoId;
    private String tipo;
    private String mensagem;
    private boolean urgente;
    @Column(name = "criada_em")
    private Instant criadaEm;
    @Column(name = "agendada_para")
    private Instant agendadaPara;
    @Column(name = "enviada_em")
    private Instant enviadaEm;

    protected Notificacao() {
    }

    public Notificacao(UUID eventoId, Mensagem mensagem, Instant criadaEm, Instant agendadaPara) {
        this.id = UUID.randomUUID();
        this.usuarioId = mensagem.usuarioId();
        this.eventoId = eventoId;
        this.tipo = mensagem.tipo();
        this.mensagem = mensagem.texto();
        this.urgente = mensagem.urgente();
        this.criadaEm = criadaEm;
        this.agendadaPara = agendadaPara;
    }

    public void enviada(Instant agora) {
        enviadaEm = agora;
    }

    public UUID id() {
        return id;
    }

    public UUID usuarioId() {
        return usuarioId;
    }

    public UUID eventoId() {
        return eventoId;
    }

    public String tipo() {
        return tipo;
    }

    public String mensagem() {
        return mensagem;
    }

    public boolean urgente() {
        return urgente;
    }

    public Instant criadaEm() {
        return criadaEm;
    }

    public Instant agendadaPara() {
        return agendadaPara;
    }

    public Instant enviadaEm() {
        return enviadaEm;
    }
}
