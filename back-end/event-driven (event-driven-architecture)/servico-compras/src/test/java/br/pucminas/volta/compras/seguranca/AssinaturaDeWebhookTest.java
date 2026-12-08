package br.pucminas.volta.compras.seguranca;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** Section 18: HMAC-SHA256 over timestamp and body, valid for 5 minutes. */
class AssinaturaDeWebhookTest {

    private static final String SEGREDO = "segredo-passo-firme-local";
    private static final String CORPO = "{\"tipo\":\"CONFIRMADA\",\"pedido\":\"PF-88231\"}";
    private static final Instant AGORA = Instant.parse("2026-12-05T13:10:00Z");
    private static final Duration CINCO_MINUTOS = Duration.ofMinutes(5);

    @Test
    void assinaturaCorretaConfere() {
        long ts = AGORA.getEpochSecond();
        String assinatura = AssinaturaDeWebhook.assinar(SEGREDO, ts, CORPO);

        assertThat(AssinaturaDeWebhook.confere(SEGREDO, String.valueOf(ts), assinatura, CORPO, AGORA, CINCO_MINUTOS))
                .isTrue();
    }

    @Test
    void corpoAlteradoNaoConfere() {
        long ts = AGORA.getEpochSecond();
        String assinatura = AssinaturaDeWebhook.assinar(SEGREDO, ts, CORPO);

        assertThat(AssinaturaDeWebhook.confere(SEGREDO, String.valueOf(ts), assinatura, CORPO.replace("PF", "XX"),
                AGORA, CINCO_MINUTOS)).isFalse();
    }

    @Test
    void outroSegredoNaoConfere() {
        long ts = AGORA.getEpochSecond();
        String assinatura = AssinaturaDeWebhook.assinar("segredo-de-outra-loja", ts, CORPO);

        assertThat(AssinaturaDeWebhook.confere(SEGREDO, String.valueOf(ts), assinatura, CORPO, AGORA, CINCO_MINUTOS))
                .isFalse();
    }

    @Test
    void avisoComMaisDeCincoMinutosNaoConfere() {
        long ts = AGORA.minusSeconds(301).getEpochSecond();
        String assinatura = AssinaturaDeWebhook.assinar(SEGREDO, ts, CORPO);

        assertThat(AssinaturaDeWebhook.confere(SEGREDO, String.valueOf(ts), assinatura, CORPO, AGORA, CINCO_MINUTOS))
                .isFalse();
    }

    @Test
    void semCabecalhosNaoConfere() {
        assertThat(AssinaturaDeWebhook.confere(SEGREDO, null, null, CORPO, AGORA, CINCO_MINUTOS)).isFalse();
        assertThat(AssinaturaDeWebhook.confere(SEGREDO, "ontem", "sha256=00", CORPO, AGORA, CINCO_MINUTOS)).isFalse();
    }
}
