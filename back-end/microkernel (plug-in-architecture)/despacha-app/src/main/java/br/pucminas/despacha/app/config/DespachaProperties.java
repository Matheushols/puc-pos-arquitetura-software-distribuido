package br.pucminas.despacha.app.config;

import br.pucminas.despacha.nucleo.cotacao.ParametrosCotacao;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.time.Duration;

/** The {@code despacha.*} block of application.yml (section 19). */
@ConfigurationProperties(prefix = "despacha")
public record DespachaProperties(Contrato contrato, Cotacao cotacao, Plugins plugins, Seguranca seguranca) {

    public record Contrato(int versaoMaiorAceita) {
    }

    public record Cotacao(int validadeMinutos, BigDecimal fatorCubagem, BigDecimal arredondamentoPesoKg, Limites limites) {

        public ParametrosCotacao parametros() {
            return new ParametrosCotacao(Duration.ofMinutes(validadeMinutos), fatorCubagem, arredondamentoPesoKg,
                    limites.pesoMaximoKg(), limites.ladoMinimoCm(), limites.ladoMaximoCm());
        }
    }

    public record Limites(BigDecimal pesoMaximoKg, int ladoMinimoCm, int ladoMaximoCm) {
    }

    public record Plugins(long tempoLimiteMs, Disjuntor disjuntor) {
    }

    public record Disjuntor(int falhasParaAbrir, int segundosAberto) {
    }

    /** @param chaveConfiguracao AES key, in Base64, that encrypts the secret fields of plugin configurations */
    public record Seguranca(String chaveConfiguracao) {
    }
}
