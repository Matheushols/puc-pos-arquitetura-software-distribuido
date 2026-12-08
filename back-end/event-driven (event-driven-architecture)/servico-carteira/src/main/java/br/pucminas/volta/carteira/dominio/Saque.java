package br.pucminas.volta.carteira.dominio;

import br.pucminas.volta.eventos.carteira.SaqueFalhou;
import br.pucminas.volta.eventos.carteira.SaquePago;
import br.pucminas.volta.eventos.carteira.SaqueSolicitado;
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

/** A PIX withdrawal (section 14.3). A provider answer repeated for a finished withdrawal changes nothing. */
@Entity
@Table(name = "saque")
public class Saque {

    @Id
    private UUID id;
    @Column(name = "usuario_id")
    private UUID usuarioId;
    private BigDecimal valor;
    @Enumerated(EnumType.STRING)
    private StatusSaque status;
    @Column(name = "id_pix")
    private String idPix;
    @Column(name = "motivo_falha")
    private String motivoFalha;
    @Column(name = "solicitado_em")
    private Instant solicitadoEm;
    @Column(name = "concluido_em")
    private Instant concluidoEm;
    @Column(name = "correlacao_id")
    private UUID correlacaoId;
    @Version
    private long versao;

    protected Saque() {
    }

    public Saque(UUID usuarioId, BigDecimal valor, Instant agora) {
        this.id = UUID.randomUUID();
        this.usuarioId = usuarioId;
        this.valor = valor;
        this.status = StatusSaque.SOLICITADO;
        this.solicitadoEm = agora;
        this.correlacaoId = UUID.randomUUID();
    }

    public SaqueSolicitado solicitado() {
        return new SaqueSolicitado(id, usuarioId, valor);
    }

    public void enviado(String idPixDoProvedor) {
        if (status == StatusSaque.SOLICITADO) {
            status = StatusSaque.EM_PROCESSAMENTO;
            idPix = idPixDoProvedor;
        }
    }

    public Optional<SaquePago> pago(Instant agora) {
        if (status != StatusSaque.EM_PROCESSAMENTO) {
            return Optional.empty();
        }
        status = StatusSaque.PAGO;
        concluidoEm = agora;
        return Optional.of(new SaquePago(id, usuarioId, valor));
    }

    public Optional<SaqueFalhou> falhou(String motivo, Instant agora) {
        if (status != StatusSaque.EM_PROCESSAMENTO) {
            return Optional.empty();
        }
        status = StatusSaque.FALHOU;
        motivoFalha = motivo;
        concluidoEm = agora;
        return Optional.of(new SaqueFalhou(id, usuarioId, valor, motivo));
    }

    public UUID id() {
        return id;
    }

    public UUID usuarioId() {
        return usuarioId;
    }

    public BigDecimal valor() {
        return valor;
    }

    public StatusSaque status() {
        return status;
    }

    public String idPix() {
        return idPix;
    }

    public String motivoFalha() {
        return motivoFalha;
    }

    public Instant solicitadoEm() {
        return solicitadoEm;
    }

    public Instant concluidoEm() {
        return concluidoEm;
    }

    public UUID correlacaoId() {
        return correlacaoId;
    }
}
