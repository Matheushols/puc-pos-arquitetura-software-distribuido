package br.pucminas.plantao.modelo.entidades;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Every call of a ticket to a room, which is also what the waiting-room TV shows. */
@Entity
@Table(name = "chamada")
public class Chamada {

    @Id
    private UUID id;

    private UUID atendimentoId;

    private UUID consultorioId;

    private int tentativa;

    private String motivoForaDaOrdem;

    private String medico;

    private Instant em;

    protected Chamada() {
    }

    public Chamada(UUID atendimentoId, UUID consultorioId, int tentativa, String motivoForaDaOrdem, String medico,
                   Instant em) {
        this.id = UUID.randomUUID();
        this.atendimentoId = atendimentoId;
        this.consultorioId = consultorioId;
        this.tentativa = tentativa;
        this.motivoForaDaOrdem = motivoForaDaOrdem;
        this.medico = medico;
        this.em = em;
    }

    public UUID getAtendimentoId() {
        return atendimentoId;
    }

    public UUID getConsultorioId() {
        return consultorioId;
    }

    public int getTentativa() {
        return tentativa;
    }

    public String getMotivoForaDaOrdem() {
        return motivoForaDaOrdem;
    }

    public String getMedico() {
        return medico;
    }

    public Instant getEm() {
        return em;
    }
}
