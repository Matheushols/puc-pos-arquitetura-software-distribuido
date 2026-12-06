package br.pucminas.despacha.app.persistencia;

import br.pucminas.despacha.app.PluginComSegredo;
import br.pucminas.despacha.nucleo.plugins.Disjuntor;
import br.pucminas.despacha.nucleo.plugins.RegistroPlugins;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Section 17: fields the plugin marks as secret are stored encrypted. */
class SegredosTest {

    private static final String CHAVE = "dGVzdGUtZGVzcGFjaGEtY2hhdmUtMzItYnl0ZXMtb2s=";

    private final CifradorDeSegredos cifrador = new CifradorDeSegredos(CHAVE);
    private final RegistroPlugins registro = new RegistroPlugins(List.of(new PluginComSegredo()), 1,
            () -> new Disjuntor(5, Duration.ofSeconds(60), Clock.systemUTC()), null);
    private final ProtecaoDeSegredos protecao = new ProtecaoDeSegredos(registro, cifrador);

    @Test
    void cifraComIvAleatorioEDecifraDeVolta() {
        String primeiro = cifrador.cifrar("tok-123");
        String segundo = cifrador.cifrar("tok-123");

        assertThat(primeiro).startsWith("cifrado:").doesNotContain("tok-123").isNotEqualTo(segundo);
        assertThat(cifrador.decifrar(primeiro)).isEqualTo("tok-123");
        assertThat(cifrador.decifrar("texto comum")).isEqualTo("texto comum");
    }

    @Test
    void chaveErradaOuAusenteNaoLe() {
        String cifrado = cifrador.cifrar("tok-123");
        CifradorDeSegredos outraChave = new CifradorDeSegredos("b3V0cmEtY2hhdmUtZGUtMzItYnl0ZXMtcGFyYS10ZXM=");

        assertThatThrownBy(() -> outraChave.decifrar(cifrado)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new CifradorDeSegredos("").cifrar("x"))
                .hasMessageContaining("despacha.seguranca.chave-configuracao");
        assertThatThrownBy(() -> new CifradorDeSegredos("YWJj")).hasMessageContaining("16, 24 ou 32 bytes");
    }

    @Test
    void protegeSoOsCamposSecretosDoEsquemaDoPlugin() {
        Map<String, String> guardado = protecao.proteger("com-segredo", Map.of("conta", "42", "token", "tok-123"));

        assertThat(guardado.get("conta")).isEqualTo("42");
        assertThat(guardado.get("token")).startsWith("cifrado:");
        assertThat(protecao.proteger("com-segredo", guardado)).isEqualTo(guardado);
        assertThat(protecao.revelar("com-segredo", guardado)).containsEntry("token", "tok-123").containsEntry("conta", "42");
        assertThat(protecao.proteger("desconhecido", Map.of("token", "x"))).containsEntry("token", "x");
    }
}
