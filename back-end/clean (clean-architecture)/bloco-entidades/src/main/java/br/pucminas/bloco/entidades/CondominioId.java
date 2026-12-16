package br.pucminas.bloco.entidades;

import java.util.Objects;
import java.util.regex.Pattern;

/** A short code chosen by the administrator, used in addresses and commands: "ipe". */
public record CondominioId(String valor) {

    private static final Pattern CODIGO = Pattern.compile("[a-z0-9][a-z0-9-]{0,39}");

    public CondominioId {
        Objects.requireNonNull(valor, "valor");
        if (!CODIGO.matcher(valor).matches()) {
            throw new IllegalArgumentException("código de condomínio inválido: " + valor);
        }
    }

    @Override
    public String toString() {
        return valor;
    }
}
