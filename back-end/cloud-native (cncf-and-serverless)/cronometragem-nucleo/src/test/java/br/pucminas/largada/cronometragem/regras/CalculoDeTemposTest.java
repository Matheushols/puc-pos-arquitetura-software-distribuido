package br.pucminas.largada.cronometragem.regras;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CalculoDeTemposTest {

    static final Instant TIRO = Instant.parse("2027-04-25T09:00:00Z");
    static final List<Ponto> PONTOS = List.of(new Ponto("LARGADA", 0, 0), new Ponto("KM5", 1, 5000),
            new Ponto("KM10", 2, 10000), new Ponto("CHEGADA", 3, 21097));

    /** T06: gross from the gun, net from the start mat. */
    @Test
    void tempo_bruto_conta_do_tiro_e_liquido_do_tapete_de_largada() {
        Tempos tempos = CalculoDeTempos.calcular(TIRO, PONTOS, Map.of("LARGADA", TIRO.plusSeconds(95),
                "KM5", TIRO.plusSeconds(1600), "KM10", TIRO.plusSeconds(3100), "CHEGADA", TIRO.plusSeconds(6600)), false);

        assertThat(tempos.bruto()).isEqualTo(Duration.ofSeconds(6600));
        assertThat(tempos.liquido()).isEqualTo(Duration.ofSeconds(6505));
        assertThat(tempos.status()).isEqualTo(StatusResultado.EXTRAOFICIAL);
    }

    /** T05. */
    @Test
    void sem_passagem_no_km_10_fica_em_verificar_fora_da_classificacao() {
        Tempos tempos = CalculoDeTempos.calcular(TIRO, PONTOS, Map.of("LARGADA", TIRO.plusSeconds(10),
                "KM5", TIRO.plusSeconds(1600), "CHEGADA", TIRO.plusSeconds(5000)), false);

        assertThat(tempos.status()).isEqualTo(StatusResultado.VERIFICAR);
        assertThat(tempos.status().classifica()).isFalse();
        assertThat(tempos.motivo()).contains("KM10");
    }

    @Test
    void o_organizador_aceita_quem_estava_em_verificar() {
        Tempos tempos = CalculoDeTempos.calcular(TIRO, PONTOS, Map.of("LARGADA", TIRO.plusSeconds(10),
                "KM5", TIRO.plusSeconds(1600), "CHEGADA", TIRO.plusSeconds(5000)), true);

        assertThat(tempos.status()).isEqualTo(StatusResultado.EXTRAOFICIAL);
    }

    @Test
    void passagem_fora_de_ordem_tambem_vai_para_verificar() {
        Tempos tempos = CalculoDeTempos.calcular(TIRO, PONTOS, Map.of("LARGADA", TIRO.plusSeconds(10),
                "KM5", TIRO.plusSeconds(3200), "KM10", TIRO.plusSeconds(3100), "CHEGADA", TIRO.plusSeconds(6000)), false);

        assertThat(tempos.status()).isEqualTo(StatusResultado.VERIFICAR);
        assertThat(tempos.motivo()).contains("fora de ordem");
    }

    @Test
    void sem_tapete_de_largada_o_liquido_e_o_bruto_e_sem_chegada_ainda_esta_em_prova() {
        Map<String, Instant> semLargada = Map.of("KM5", TIRO.plusSeconds(1600), "KM10", TIRO.plusSeconds(3100),
                "CHEGADA", TIRO.plusSeconds(6000));
        assertThat(CalculoDeTempos.calcular(TIRO, PONTOS, semLargada, true).liquido()).isEqualTo(Duration.ofSeconds(6000));
        assertThat(CalculoDeTempos.calcular(TIRO, PONTOS, Map.of("KM5", TIRO.plusSeconds(1600)), false).status())
                .isEqualTo(StatusResultado.EM_PROVA);
    }
}
