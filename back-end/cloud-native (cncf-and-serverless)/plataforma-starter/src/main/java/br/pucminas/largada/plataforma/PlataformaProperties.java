package br.pucminas.largada.plataforma;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.Map;

/**
 * @param chaves         channel name to key, from the sealed secret "chaves-de-canal"
 * @param cifraSegredo   encrypts names of runners at rest and inside events
 * @param cpfHashSegredo keyed hash that finds a CPF without storing it
 */
@ConfigurationProperties("largada")
public record PlataformaProperties(@DefaultValue("largada") String nomeDoServico, String natsUrl, String brokerUrl,
                                   String cifraSegredo, String cpfHashSegredo, Map<String, String> chaves,
                                   S3 s3) {

    public PlataformaProperties {
        chaves = chaves == null ? Map.of() : Map.copyOf(chaves);
    }

    /** @param urlPublica the address that goes into signed URLs, the one a runner can reach */
    public record S3(String url, String urlPublica, String chave, String segredo) {
    }
}
