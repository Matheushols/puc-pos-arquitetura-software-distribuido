package br.pucminas.navalha.modelo.entidades;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

/** A client of one salon, identified by e-mail (RN09). The same person in another salon is another client (LGPD). */
@Entity
public class Cliente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Salao salao;

    private String nome;
    private String email;
    private String telefone;

    protected Cliente() {
    }

    public Cliente(Salao salao, String nome, String email, String telefone) {
        this.salao = salao;
        this.email = email;
        atualizarContato(nome, telefone);
    }

    public void atualizarContato(String nome, String telefone) {
        this.nome = nome;
        this.telefone = telefone;
    }

    public String primeiroNome() {
        return nome.strip().split("\\s+")[0];
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getEmail() {
        return email;
    }

    public String getTelefone() {
        return telefone;
    }
}
