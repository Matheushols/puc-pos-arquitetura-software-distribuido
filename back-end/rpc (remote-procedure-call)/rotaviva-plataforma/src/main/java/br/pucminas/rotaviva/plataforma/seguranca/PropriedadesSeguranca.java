package br.pucminas.rotaviva.plataforma.seguranca;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param tokens             bearer tokens of the test arrangement, as {@code token=PAPEL:sujeito} separated by commas
 * @param servicosConfiaveis certificate names of the services and of the edge (they may forward x-forwarded-client-cert)
 */
@ConfigurationProperties("rotaviva.seguranca")
public record PropriedadesSeguranca(
        @DefaultValue("") String tokens,
        @DefaultValue("rotaviva-servicos") List<String> servicosConfiaveis) {
}
