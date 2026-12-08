package br.pucminas.pulso.acesso.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** A turnstile installed in a unit. */
@Entity
@Table(schema = "acesso", name = "catraca")
public class Catraca {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "unidade_id", nullable = false)
    private Long unidadeId;

    @Column(nullable = false)
    private String identificador;

    @Column(name = "ultima_lista_em")
    private Instant ultimaListaEm;

    protected Catraca() {
    }

    public Catraca(Long unidadeId, String identificador) {
        this.unidadeId = unidadeId;
        this.identificador = identificador;
    }

    public void registrarDownloadDaLista(Instant agora) {
        this.ultimaListaEm = agora;
    }

    public Long getId() {
        return id;
    }

    public Long getUnidadeId() {
        return unidadeId;
    }

    public String getIdentificador() {
        return identificador;
    }

    public Instant getUltimaListaEm() {
        return ultimaListaEm;
    }
}
