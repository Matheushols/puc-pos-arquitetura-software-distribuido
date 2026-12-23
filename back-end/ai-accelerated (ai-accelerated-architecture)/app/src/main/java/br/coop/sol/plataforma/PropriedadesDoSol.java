package br.coop.sol.plataforma;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.ZoneId;

@ConfigurationProperties("sol")
public record PropriedadesDoSol(ZoneId fuso, String chaveCifra, String senhaInicial, String webhookSecret,
                                Relogio relogio) {

    /** Empty means the real clock. */
    public record Relogio(String inicio) {
    }

    /** Secrets have no default: the application does not start without them. */
    public static String exigir(String valor, String variavel) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalStateException(variavel + " não foi informada. Veja o .env.exemplo.");
        }
        return valor;
    }
}
