package br.pucminas.plantao;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** The {@code plantao.*} settings of section 20.4. */
@ConfigurationProperties("plantao")
public record PlantaoProperties(String fuso, int tiqueSegundos, int atencaoPercentual, int chamadasMaximas,
                                int intervaloChamadasMinutos, String chaveCifraDados, String senhaInicial,
                                Relogio relogio) {

    /**
     * Optional ISO instant the clock starts from, so the night of section 16 can be replayed on any date, and how
     * many times faster than real time it runs (the {@code demo} profile uses 20).
     */
    public record Relogio(String inicio, int aceleracao) {
    }
}
