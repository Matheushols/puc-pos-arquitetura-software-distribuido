package br.pucminas.lastro.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** A line of the file that was diverted, with the reason (RN08). */
@Entity
@Table(name = "item_quarentena")
public class ItemQuarentena {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "importacao_id")
    private Importacao importacao;

    @Column(nullable = false)
    private int linha;

    @Column(name = "conteudo_original", nullable = false, length = 1000)
    private String conteudoOriginal;

    @Column(nullable = false, length = 120)
    private String motivo;

    protected ItemQuarentena() {
    }

    public ItemQuarentena(Importacao importacao, int linha, String conteudoOriginal, String motivo) {
        this.importacao = importacao;
        this.linha = linha;
        this.conteudoOriginal = conteudoOriginal;
        this.motivo = motivo;
    }

    public Long getId() {
        return id;
    }

    public int getLinha() {
        return linha;
    }

    public String getConteudoOriginal() {
        return conteudoOriginal;
    }

    public String getMotivo() {
        return motivo;
    }
}
