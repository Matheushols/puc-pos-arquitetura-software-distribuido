package br.pucminas.pulso.entrada;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Optional;

/** Finds the client of an API key. The comparison takes the same time whether the key is close or not. */
@Component
public class Clientes {

    private final EntradaProperties propriedades;

    public Clientes(EntradaProperties propriedades) {
        this.propriedades = propriedades;
    }

    public Optional<EntradaProperties.Cliente> daChave(String chave) {
        if (chave == null || chave.isBlank()) {
            return Optional.empty();
        }
        byte[] recebida = chave.getBytes(StandardCharsets.UTF_8);
        return propriedades.clientes().stream()
                .filter(cliente -> MessageDigest.isEqual(cliente.chave().getBytes(StandardCharsets.UTF_8), recebida))
                .findFirst();
    }
}
