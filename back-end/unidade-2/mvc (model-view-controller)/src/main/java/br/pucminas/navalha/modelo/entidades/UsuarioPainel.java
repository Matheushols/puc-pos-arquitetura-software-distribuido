package br.pucminas.navalha.modelo.entidades;

import br.pucminas.navalha.modelo.valores.Perfil;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/** A person who signs in to the panel: the manager of a salon, or one of its professionals. */
@Entity
public class UsuarioPainel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long salaoId;
    private Long profissionalId;
    private String email;
    private String senhaHash;

    @Enumerated(EnumType.STRING)
    private Perfil perfil;

    protected UsuarioPainel() {
    }

    public void definirSenhaHash(String senhaHash) {
        this.senhaHash = senhaHash;
    }

    public Long getId() {
        return id;
    }

    public Long getSalaoId() {
        return salaoId;
    }

    public Long getProfissionalId() {
        return profissionalId;
    }

    public String getEmail() {
        return email;
    }

    public String getSenhaHash() {
        return senhaHash;
    }

    public Perfil getPerfil() {
        return perfil;
    }
}
