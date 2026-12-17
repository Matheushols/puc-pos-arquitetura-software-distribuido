package br.pucminas.rotaviva.plataforma.seguranca;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Static bearer tokens of the test arrangement. In production the panel and the app would present
 * an OpenID Connect access token, validated by its signature; the role and subject would come from its claims.
 */
public final class TabelaDeTokens {

    public record Titular(Papel papel, String sujeito) {
    }

    private final Map<String, Titular> titulares;

    private TabelaDeTokens(Map<String, Titular> titulares) {
        this.titulares = titulares;
    }

    /** Parses {@code token=PAPEL:sujeito,token2=PAPEL:sujeito}. */
    public static TabelaDeTokens ler(String configuracao) {
        Map<String, Titular> titulares = new HashMap<>();
        for (String entrada : configuracao.split(",")) {
            if (entrada.isBlank()) {
                continue;
            }
            String[] tokenETitular = entrada.trim().split("=", 2);
            String[] papelESujeito = tokenETitular[1].split(":", 2);
            titulares.put(tokenETitular[0], new Titular(Papel.valueOf(papelESujeito[0]), papelESujeito[1]));
        }
        return new TabelaDeTokens(Map.copyOf(titulares));
    }

    public Optional<Titular> titular(String token) {
        return Optional.ofNullable(titulares.get(token));
    }
}
