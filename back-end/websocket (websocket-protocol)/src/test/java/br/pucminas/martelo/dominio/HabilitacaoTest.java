package br.pucminas.martelo.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class HabilitacaoTest {

    private final Habilitacao solicitada = Habilitacao.solicitar(UUID.randomUUID(), UUID.randomUUID());

    @Test
    void rn06_descontaOsLotesJaArrematados() {
        Arremate primeiro = Arremate.calcular(solicitada.compradorId(), new BigDecimal("3350.00"), 30,
                new BigDecimal("5.00"));

        Habilitacao depois = solicitada.aprovar(new BigDecimal("120000")).comprometer(primeiro);

        assertThat(depois.disponivel()).isEqualByComparingTo("14475.00");
        assertThat(depois.comporta(primeiro)).isFalse();
    }

    @Test
    void suspensaVoltaASerAprovada() {
        Habilitacao suspensa = solicitada.aprovar(BigDecimal.TEN).suspender();

        assertThat(suspensa.aprovada()).isFalse();
        assertThat(suspensa.aprovar(BigDecimal.TEN).aprovada()).isTrue();
    }

    @Test
    void recusadaEhDefinitiva() {
        Habilitacao recusada = solicitada.recusar();

        assertThatThrownBy(() -> recusada.aprovar(BigDecimal.TEN)).isInstanceOf(ErroDePregao.class);
        assertThatThrownBy(solicitada::suspender).isInstanceOf(ErroDePregao.class);
    }

    @Test
    void apelidoSoTemPrimeiroNomeECidade() {
        assertThat(Comprador.apelido("Beatriz Helena Prado", "Goiânia/GO")).isEqualTo("Beatriz · Goiânia/GO");
    }
}
