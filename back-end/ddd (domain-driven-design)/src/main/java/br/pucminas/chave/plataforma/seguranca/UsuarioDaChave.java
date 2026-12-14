package br.pucminas.chave.plataforma.seguranca;

import br.pucminas.chave.comum.PessoaId;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.Collection;
import java.util.stream.Stream;

/** A signed-in person: the login plus the {@link PessoaId} the contexts use. */
public class UsuarioDaChave extends User {

    private final PessoaId pessoaId;
    private final String nome;
    private final String email;

    UsuarioDaChave(String login, String senhaCodificada, PessoaId pessoaId, String nome, String email,
                   Collection<String> papeis) {
        super(login, senhaCodificada, Stream.concat(Stream.of("PESSOA"), papeis.stream())
                .map(papel -> new SimpleGrantedAuthority("ROLE_" + papel)).toList());
        this.pessoaId = pessoaId;
        this.nome = nome;
        this.email = email;
    }

    public PessoaId pessoaId() {
        return pessoaId;
    }

    public String nome() {
        return nome;
    }

    public String email() {
        return email;
    }
}
