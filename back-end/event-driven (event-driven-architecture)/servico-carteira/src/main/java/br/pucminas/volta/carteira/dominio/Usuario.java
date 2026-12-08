package br.pucminas.volta.carteira.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** RF01. E-mail and PIX key arrive here already encrypted: the domain never holds them in clear. */
@Entity
@Table(name = "usuario")
public class Usuario {

    @Id
    private UUID id;
    private String nome;
    @Column(name = "email_cifrado")
    private String emailCifrado;
    @Column(name = "email_hash")
    private String emailHash;
    @Column(name = "chave_pix_cifrada")
    private String chavePixCifrada;
    @Column(name = "codigo_indicacao")
    private String codigoIndicacao;
    @Column(name = "indicado_por")
    private UUID indicadoPor;
    @Column(name = "criado_em")
    private Instant criadoEm;

    protected Usuario() {
    }

    public Usuario(String nome, String emailCifrado, String emailHash, String chavePixCifrada, String codigoIndicacao,
                   UUID indicadoPor, Instant agora) {
        this.id = UUID.randomUUID();
        this.nome = nome;
        this.emailCifrado = emailCifrado;
        this.emailHash = emailHash;
        this.chavePixCifrada = chavePixCifrada;
        this.codigoIndicacao = codigoIndicacao;
        this.indicadoPor = indicadoPor;
        this.criadoEm = agora;
    }

    public UUID id() {
        return id;
    }

    public String nome() {
        return nome;
    }

    public String chavePixCifrada() {
        return chavePixCifrada;
    }

    public String codigoIndicacao() {
        return codigoIndicacao;
    }

    public UUID indicadoPor() {
        return indicadoPor;
    }

    public Instant criadoEm() {
        return criadoEm;
    }
}
