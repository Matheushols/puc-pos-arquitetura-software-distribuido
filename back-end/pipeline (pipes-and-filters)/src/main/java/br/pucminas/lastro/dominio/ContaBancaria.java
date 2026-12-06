package br.pucminas.lastro.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "conta_bancaria")
public class ContaBancaria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String apelido;

    @Column(name = "codigo_banco", nullable = false, length = 10)
    private String codigoBanco;

    @Column(nullable = false, length = 10)
    private String agencia;

    @Column(nullable = false, length = 20)
    private String numero;

    @Embedded
    private LayoutCsv layoutCsv;

    protected ContaBancaria() {
    }

    public ContaBancaria(String apelido, String codigoBanco, String agencia, String numero, LayoutCsv layoutCsv) {
        this.apelido = apelido;
        this.codigoBanco = codigoBanco;
        this.agencia = agencia;
        this.numero = numero;
        this.layoutCsv = layoutCsv;
    }

    public Long getId() {
        return id;
    }

    public String getApelido() {
        return apelido;
    }

    public String getCodigoBanco() {
        return codigoBanco;
    }

    public String getAgencia() {
        return agencia;
    }

    public String getNumero() {
        return numero;
    }

    /** Null when the account only imports OFX. */
    public LayoutCsv getLayoutCsv() {
        return layoutCsv;
    }
}
