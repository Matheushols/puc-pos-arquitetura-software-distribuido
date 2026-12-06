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

/** A bill proposed for an entry, waiting for a person to confirm (RN17). */
@Entity
@Table(name = "sugestao")
public class Sugestao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lancamento_id")
    private Lancamento lancamento;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "titulo_id")
    private Titulo titulo;

    @Column(nullable = false)
    private int pontuacao;

    @Column(nullable = false)
    private int posicao;

    protected Sugestao() {
    }

    Sugestao(Lancamento lancamento, Titulo titulo, int pontuacao, int posicao) {
        this.lancamento = lancamento;
        this.titulo = titulo;
        this.pontuacao = pontuacao;
        this.posicao = posicao;
    }

    public Titulo getTitulo() {
        return titulo;
    }

    public int getPontuacao() {
        return pontuacao;
    }

    public int getPosicao() {
        return posicao;
    }
}
