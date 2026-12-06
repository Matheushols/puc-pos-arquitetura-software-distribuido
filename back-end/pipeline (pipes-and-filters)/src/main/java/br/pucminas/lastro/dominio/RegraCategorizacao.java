package br.pucminas.lastro.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** RN12: the text is stored normalized, so it is compared exactly like the history. */
@Entity
@Table(name = "regra_categorizacao")
public class RegraCategorizacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String texto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Sentido sentido;

    @Column(nullable = false, length = 80)
    private String categoria;

    @Column(nullable = false)
    private int prioridade;

    @Column(name = "registrar_sem_titulo", nullable = false)
    private boolean registrarSemTitulo;

    protected RegraCategorizacao() {
    }

    public RegraCategorizacao(String texto, Sentido sentido, String categoria, int prioridade,
                              boolean registrarSemTitulo) {
        this.texto = TextoExtrato.normalizar(texto);
        this.sentido = sentido;
        this.categoria = categoria;
        this.prioridade = prioridade;
        this.registrarSemTitulo = registrarSemTitulo;
    }

    public void priorizar(int novaPrioridade) {
        this.prioridade = novaPrioridade;
    }

    public Long getId() {
        return id;
    }

    public String getTexto() {
        return texto;
    }

    public Sentido getSentido() {
        return sentido;
    }

    public String getCategoria() {
        return categoria;
    }

    public int getPrioridade() {
        return prioridade;
    }

    public boolean isRegistrarSemTitulo() {
        return registrarSemTitulo;
    }
}
