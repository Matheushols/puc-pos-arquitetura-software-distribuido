package br.pucminas.plantao.modelo.entidades;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

/** A staff member, or the technical user of the waiting-room TV. */
@Entity
@Table(name = "usuario")
public class Usuario {

    @Id
    private UUID id;

    private String login;

    private String nome;

    @Enumerated(EnumType.STRING)
    private Perfil perfil;

    private String senhaHash;

    protected Usuario() {
    }

    public boolean temSenha() {
        return senhaHash != null;
    }

    public void definirSenhaHash(String hash) {
        this.senhaHash = hash;
    }

    public UUID getId() {
        return id;
    }

    public String getLogin() {
        return login;
    }

    public String getNome() {
        return nome;
    }

    public Perfil getPerfil() {
        return perfil;
    }

    public String getSenhaHash() {
        return senhaHash;
    }
}
