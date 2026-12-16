package br.pucminas.bloco.aplicacao.config;

import br.pucminas.bloco.casosdeuso.comum.Papel;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.ZoneId;
import java.util.List;

@ConfigurationProperties("bloco")
public record PropriedadesDoBloco(ZoneId fuso, String webhookSecret, String boletoUrl, String emailRemetente,
                                  String relogioInicio, List<Usuario> usuarios) {

    /** A sample user. {@code condominio} and {@code unidade} only for síndicos and condôminos. */
    public record Usuario(String login, Papel papel, String condominio, String unidade, String token) {
    }

    public PropriedadesDoBloco {
        usuarios = usuarios == null ? List.of() : List.copyOf(usuarios);
    }
}
