package br.pucminas.navalha;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** The {@code navalha.*} settings of section 20.4. */
@ConfigurationProperties("navalha")
public record NavalhaProperties(String urlPublica, int lembreteHorasAntes, Sinal sinal, Faltas faltas, Pix pix,
                                Painel painel, Relogio relogio) {

    /** RN09 and RN10: the deposit percentage and how long it holds the slot. */
    public record Sinal(int percentual, int prazoMinutos) {
    }

    /** RN09: how many no-shows within how many days make the deposit mandatory. */
    public record Faltas(int limite, int janelaDias) {
    }

    /** Section 18: the HMAC secret of the webhook, and whether the simulated provider is on. */
    public record Pix(String segredoWebhook, boolean simulado) {
    }

    /** The initial password of the sample panel users and the sign-in attempt limit (section 18). */
    public record Painel(String senhaExemplo, int tentativasLogin, int bloqueioLoginMinutos) {
    }

    /** Optional ISO instant the clock starts from, so the section 20.6 script can run on 2026-12-19. */
    public record Relogio(String inicio) {
    }
}
