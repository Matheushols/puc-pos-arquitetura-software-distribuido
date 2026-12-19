package br.pucminas.garagem.interacoes.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class PropostaTest {

    private static final Instant AGORA = Instant.parse("2027-03-06T13:23:00Z");

    @Test
    void minimoESetentaPorCentoSemArredondarParaBaixo() {
        assertThat(Proposta.minimo(new BigDecimal("66900.00"))).isEqualByComparingTo("46830.00");
        assertThat(Proposta.minimo(new BigDecimal("10000.01"))).isEqualByComparingTo("7000.01");
    }

    @Test
    void expiraEmQuarentaEOitoHorasEAContrapropostaRenovaOPrazo() {
        Proposta proposta = Proposta.abrir(UUID.randomUUID(), UUID.randomUUID(), new BigDecimal("64000.00"), AGORA);
        assertThat(proposta.expiraEm()).isEqualTo("2027-03-08T13:23:00Z");
        assertThat(proposta.expirou(proposta.expiraEm().minusSeconds(1))).isFalse();
        assertThat(proposta.expirou(proposta.expiraEm())).isTrue();
        assertThat(proposta.com(StatusProposta.ACEITA).expirou(proposta.expiraEm())).isFalse();

        Proposta contraproposta = proposta.contrapropor(new BigDecimal("65500.00"), AGORA.plusSeconds(3600));
        assertThat(contraproposta.expiraEm()).isEqualTo("2027-03-08T14:23:00Z");
        assertThat(contraproposta.valor()).isEqualByComparingTo("64000.00");
    }
}
