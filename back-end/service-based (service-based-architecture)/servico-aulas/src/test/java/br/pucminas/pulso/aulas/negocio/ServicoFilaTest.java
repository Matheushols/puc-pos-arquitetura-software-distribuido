package br.pucminas.pulso.aulas.negocio;

import br.pucminas.pulso.aulas.dominio.Aula;
import br.pucminas.pulso.aulas.dominio.Modalidade;
import br.pucminas.pulso.aulas.dominio.Reserva;
import br.pucminas.pulso.aulas.dominio.StatusReserva;
import br.pucminas.pulso.aulas.negocio.erros.FilaCheiaException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** RN08 to RN10 without Spring or database (section 18.1). */
class ServicoFilaTest {

    /** Saturday, 12/12/2026, 9h in Belo Horizonte. */
    private static final Instant INICIO = Instant.parse("2026-12-12T12:00:00Z");

    private final ServicoFila fila = new ServicoFila();
    private final Aula spinning = new Aula(new Modalidade("Spinning", 45), 1L, "Carla", INICIO, 20);
    private final List<Reserva> reservas = new ArrayList<>();

    @Test
    @DisplayName("T09: o 21º aluno numa aula de 20 vai para a fila, posição 1")
    void t09VinteEUmVaiParaFila() {
        lotar();

        assertThat(fila.lugarPara(spinning, reservas)).isEqualTo(new Lugar(StatusReserva.EM_FILA, 1));
    }

    @Test
    @DisplayName("T10: o 11º aluno na fila recebe fila cheia")
    void t10FilaCheia() {
        lotar();
        for (int posicao = 1; posicao <= 10; posicao++) {
            reservas.add(reserva(100L + posicao, Reserva.naFila(1L, 100L + posicao, INICIO.minusSeconds(3600), posicao)));
        }

        assertThatThrownBy(() -> fila.lugarPara(spinning, reservas)).isInstanceOf(FilaCheiaException.class);
    }

    @Test
    @DisplayName("T11: cancelamento 13 h antes não conta falta e promove o primeiro da fila")
    void t11TrezeHorasAntes() {
        List<Reserva> confirmadas = lotar();
        Reserva joao = naFila(201, 1);
        Reserva ana = naFila(202, 2);

        ResultadoCancelamento resultado = fila.cancelar(confirmadas.get(0), spinning, reservas, antes(Duration.ofHours(13)));

        assertThat(resultado.contouFalta()).isFalse();
        assertThat(resultado.cancelada().getStatus()).isEqualTo(StatusReserva.CANCELADA);
        assertThat(resultado.promovida()).containsSame(joao);
        assertThat(joao.getStatus()).isEqualTo(StatusReserva.CONFIRMADA);
        assertThat(ana.getPosicaoFila()).isEqualTo(1);
    }

    @Test
    @DisplayName("T12: cancelamento 40 min antes conta falta e ainda promove o primeiro da fila")
    void t12QuarentaMinutosAntes() {
        List<Reserva> confirmadas = lotar();
        Reserva ana = naFila(202, 1);

        ResultadoCancelamento resultado = fila.cancelar(confirmadas.get(1), spinning, reservas, antes(Duration.ofMinutes(40)));

        assertThat(resultado.contouFalta()).isTrue();
        assertThat(resultado.cancelada().getStatus()).isEqualTo(StatusReserva.CANCELADA_TARDE);
        assertThat(resultado.promovida()).containsSame(ana);
    }

    @Test
    @DisplayName("T13: cancelamento 20 min antes conta falta, a vaga fica livre e a fila não anda")
    void t13VinteMinutosAntes() {
        List<Reserva> confirmadas = lotar();
        Reserva ana = naFila(202, 1);

        ResultadoCancelamento resultado = fila.cancelar(confirmadas.get(2), spinning, reservas, antes(Duration.ofMinutes(20)));

        assertThat(resultado.contouFalta()).isTrue();
        assertThat(resultado.promovida()).isEmpty();
        assertThat(ana.getStatus()).isEqualTo(StatusReserva.EM_FILA);
        assertThat(fila.lugarPara(spinning, reservas)).isEqualTo(new Lugar(StatusReserva.CONFIRMADA, null));
    }

    @Test
    @DisplayName("RN09: até 2 h antes, exatamente, ainda é sem falta")
    void limiteDeDuasHoras() {
        List<Reserva> confirmadas = lotar();

        assertThat(fila.cancelar(confirmadas.get(0), spinning, reservas, antes(Duration.ofHours(2))).contouFalta()).isFalse();
    }

    @Test
    @DisplayName("Sair da fila nunca conta falta e reorganiza as posições")
    void sairDaFila() {
        lotar();
        Reserva joao = naFila(201, 1);
        Reserva ana = naFila(202, 2);

        ResultadoCancelamento resultado = fila.cancelar(joao, spinning, reservas, antes(Duration.ofMinutes(10)));

        assertThat(resultado.contouFalta()).isFalse();
        assertThat(ana.getPosicaoFila()).isEqualTo(1);
    }

    private List<Reserva> lotar() {
        List<Reserva> confirmadas = new ArrayList<>();
        for (long aluno = 1; aluno <= 20; aluno++) {
            confirmadas.add(reserva(aluno, Reserva.confirmada(1L, aluno, INICIO.minus(Duration.ofHours(47)))));
        }
        return confirmadas;
    }

    private Reserva naFila(long aluno, int posicao) {
        return reserva(aluno, Reserva.naFila(1L, aluno, INICIO.minus(Duration.ofHours(46)), posicao));
    }

    private Reserva reserva(long id, Reserva reserva) {
        ReflectionTestUtils.setField(reserva, "id", id);
        reservas.add(reserva);
        return reserva;
    }

    private static Instant antes(Duration quanto) {
        return INICIO.minus(quanto);
    }
}
