package br.pucminas.rango.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "endereco")
public class Endereco {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cliente_id")
    private Cliente cliente;

    @Column(nullable = false, length = 40)
    private String apelido;

    @Column(nullable = false, length = 160)
    private String logradouro;

    @Column(nullable = false, length = 10)
    private String numero;

    @Column(nullable = false, length = 80)
    private String bairro;

    @Column(nullable = false, length = 80)
    private String cidade;

    @Column(nullable = false, length = 8)
    private String cep;

    @Embedded
    private Localizacao localizacao;

    protected Endereco() {
    }

    public Endereco(Cliente cliente, String apelido, String logradouro, String numero,
                    String bairro, String cidade, String cep, Localizacao localizacao) {
        this.cliente = cliente;
        this.apelido = apelido;
        this.logradouro = logradouro;
        this.numero = numero;
        this.bairro = bairro;
        this.cidade = cidade;
        this.cep = cep;
        this.localizacao = localizacao;
    }

    /** One-line address copied into the order, so later edits do not change past orders. */
    public String descricaoCompleta() {
        return "%s, %s - %s, %s".formatted(logradouro, numero, bairro, cidade);
    }

    public boolean pertenceAo(Cliente outro) {
        return cliente.getId().equals(outro.getId());
    }

    public Long getId() {
        return id;
    }

    public Cliente getCliente() {
        return cliente;
    }

    public String getApelido() {
        return apelido;
    }

    public String getLogradouro() {
        return logradouro;
    }

    public String getNumero() {
        return numero;
    }

    public String getBairro() {
        return bairro;
    }

    public String getCidade() {
        return cidade;
    }

    public String getCep() {
        return cep;
    }

    public Localizacao getLocalizacao() {
        return localizacao;
    }
}
