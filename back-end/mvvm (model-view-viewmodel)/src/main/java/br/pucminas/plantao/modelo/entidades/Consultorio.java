package br.pucminas.plantao.modelo.entidades;

import br.pucminas.plantao.modelo.excecoes.TransicaoInvalidaException;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.util.UUID;

import static br.pucminas.plantao.modelo.entidades.EstadoConsultorio.DESLOCADO;
import static br.pucminas.plantao.modelo.entidades.EstadoConsultorio.FECHADO;
import static br.pucminas.plantao.modelo.entidades.EstadoConsultorio.LIVRE;
import static br.pucminas.plantao.modelo.entidades.EstadoConsultorio.OCUPADO;

/** RF08 and RN11: a consulting room and who is in it. The version guards two calls at the same time. */
@Entity
@Table(name = "consultorio")
public class Consultorio {

    @Id
    private UUID id;

    private String nome;

    @Enumerated(EnumType.STRING)
    private EstadoConsultorio estado;

    private UUID atendimentoAtual;

    @Version
    private long versao;

    protected Consultorio() {
    }

    public Consultorio(String nome) {
        this.id = UUID.randomUUID();
        this.nome = nome;
        this.estado = FECHADO;
    }

    public void ocupar(UUID atendimento) {
        exigirEstado("chamar um paciente", LIVRE);
        this.estado = OCUPADO;
        this.atendimentoAtual = atendimento;
    }

    public void liberar() {
        exigirEstado("liberar", OCUPADO);
        this.estado = LIVRE;
        this.atendimentoAtual = null;
    }

    public void abrir() {
        exigirEstado("abrir", FECHADO);
        this.estado = LIVRE;
    }

    public void fechar() {
        exigirEstado("fechar", LIVRE);
        this.estado = FECHADO;
    }

    /** RN11: the doctor went to the emergency room; the room waits for them. */
    public void deslocar() {
        exigirEstado("deslocar o médico de", LIVRE);
        this.estado = DESLOCADO;
    }

    public void retornar() {
        exigirEstado("marcar o retorno do médico a", DESLOCADO);
        this.estado = LIVRE;
    }

    private void exigirEstado(String acao, EstadoConsultorio esperado) {
        if (estado != esperado) {
            throw new TransicaoInvalidaException("Não é possível " + acao + " o " + nome
                    + ": ele está " + estado.rotulo().toLowerCase());
        }
    }

    public UUID getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public EstadoConsultorio getEstado() {
        return estado;
    }

    public UUID getAtendimentoAtual() {
        return atendimentoAtual;
    }
}
