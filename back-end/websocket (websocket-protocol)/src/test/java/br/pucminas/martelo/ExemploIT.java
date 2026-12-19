package br.pucminas.martelo;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;
import java.util.stream.LongStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;

import br.pucminas.martelo.aplicacao.ConsultaDoPregao;
import br.pucminas.martelo.teste.ClienteDeTeste;
import br.pucminas.martelo.teste.InstanciaDeTeste;
import br.pucminas.martelo.teste.Pregao;
import br.pucminas.martelo.teste.RelogioDeTeste;

/**
 * T24: section 16 from 20:30:00 to 20:32:35, with three instances and the clock moved by the test. Bids 10 and 11
 * also fall in the last 30 seconds, so RN08 already extends the lot there.
 */
class ExemploIT {

    private final InstanciaDeTeste um = InstanciaDeTeste.permanente(1);
    private final InstanciaDeTeste dois = InstanciaDeTeste.permanente(2);
    private final InstanciaDeTeste tres = InstanciaDeTeste.permanente(3);

    private Pregao pregao;
    private ClienteDeTeste antonio;
    private ClienteDeTeste beatriz;
    private ClienteDeTeste carlos;

    @AfterEach
    void soltarORelogio() {
        RelogioDeTeste.UNICO.soltar();
    }

    @Test
    void t24_lote14() {
        as("20:30:00");
        pregao = new Pregao(um);
        UUID usuarioBeatriz = pregao.comprador("Beatriz Prado", "Goiânia/GO", "120000.00");
        antonio = pregao.abrir().conectar(um, pregao.comprador("Antônio Ferreira", "Uberaba/MG", "150000.00"));
        beatriz = pregao.conectar(dois, usuarioBeatriz);
        carlos = pregao.conectar(tres, pregao.comprador("Carlos Duarte", "Campo Grande/MS", "105000.00"));

        lance(2, "20:30:05", antonio, "2800.00", "20:32:00");
        lance(3, "20:30:20", beatriz, "2850.00", "20:32:00");
        lance(4, "20:30:41", carlos, "2900.00", "20:32:00");
        lance(5, "20:30:58", antonio, "2950.00", "20:32:00");
        lance(6, "20:31:06", beatriz, "3000.00", "20:32:00");
        beatriz.comSeq(6);

        beatriz.close();
        lance(7, "20:31:11", carlos, "3050.00", "20:32:00");
        lance(8, "20:31:14", antonio, "3100.00", "20:32:00");
        lance(9, "20:31:17", carlos, "3150.00", "20:32:00");
        as("20:31:18");
        beatriz = ClienteDeTeste.conectar(tres, usuarioBeatriz, "comprador")
                .entrar(pregao.leilao, Map.of(Pregao.LOTE, 6L));
        JsonNode estado = beatriz.proxima("ESTADO_LOTE");
        assertThat(beatriz.sequencias()).containsExactly(7L, 8L, 9L);
        assertThat(estado.at("/dados/valor").asText()).isEqualTo("3150.00");
        assertThat(estado.at("/dados/fimPrevisto").asText()).isEqualTo(instante("20:32:00").toString());

        lance(10, "20:31:30.412", antonio, "3200.00", "20:32:00.412");
        carlos.lancar(pregao.leilao, Pregao.LOTE, "3200.00", "c-17");
        conferirRecusa("LANCE_DESATUALIZADO", "3200.00", "3250.00");

        lance(11, "20:31:41", beatriz, "3250.00", "20:32:11");
        lance(12, "20:31:48", carlos, "3300.00", "20:32:18");
        lance(13, "20:32:05", beatriz, "3350.00", "20:32:35");

        as("20:32:20");
        carlos.lancar(pregao.leilao, Pregao.LOTE, "3400.00", "c-19");
        conferirRecusa("LIMITE_DE_CREDITO", "3350.00", "3400.00");

        as("20:32:35");
        conferirMartelo();
        conferirRegistro();
    }

    private void lance(long seq, String hora, ClienteDeTeste quem, String valor, String fim) {
        as(hora);
        quem.lancar(pregao.leilao, Pregao.LOTE, valor, "lance-" + seq);
        JsonNode aceito = antonio.comSeq(seq);
        assertThat(aceito.at("/dados/valor").asText()).isEqualTo(valor);
        assertThat(aceito.at("/dados/fimPrevisto").asText()).isEqualTo(instante(fim).toString());
        assertThat(aceito.at("/dados/prorrogado").asBoolean()).isEqualTo(seq >= 10);
    }

    private void conferirRecusa(String motivo, String atual, String proximo) {
        JsonNode recusa = carlos.proxima("LANCE_RECUSADO");
        assertThat(recusa.has("seq")).isFalse();
        assertThat(recusa.at("/dados/motivo").asText()).isEqualTo(motivo);
        assertThat(recusa.at("/dados/valorAtual").asText()).isEqualTo(atual);
        assertThat(recusa.at("/dados/proximoValido").asText()).isEqualTo(proximo);
    }

    private void conferirMartelo() {
        JsonNode encerrado = antonio.proxima("LOTE_ENCERRADO");
        assertThat(encerrado.path("seq").asLong()).isEqualTo(14);
        assertThat(encerrado.at("/dados/vencedor").asText()).isEqualTo("Beatriz · Goiânia/GO");
        assertThat(encerrado.at("/dados/totalLote").asText()).isEqualTo("100500.00");
        assertThat(encerrado.at("/dados").has("comissao")).isFalse();

        JsonNode conta = beatriz.proxima("ARREMATE").path("dados");
        assertThat(conta.path("comissao").asText()).isEqualTo("5025.00");
        assertThat(conta.path("totalComprador").asText()).isEqualTo("105525.00");
        assertThat(conta.path("limiteDisponivel").asText()).isEqualTo("14475.00");
        assertThat(antonio.recebidas("ARREMATE")).isEmpty();
    }

    private void conferirRegistro() {
        assertThat(antonio.sequencias()).isEqualTo(LongStream.rangeClosed(2, 14).boxed().toList());
        assertThat(pregao.eventos()).isEqualTo(14);
        assertThat(pregao.lances("la.resultado = 'ACEITO'")).isEqualTo(12);
        assertThat(pregao.lances("la.resultado = 'RECUSADO'")).isEqualTo(2);
        assertThat(pregao.lances("la.instancia = 'martelo-2'")).isEqualTo(2);
        assertThat(um.bean(ConsultaDoPregao.class).lotes(pregao.leilao).getFirst().arremate().comissao())
                .isEqualByComparingTo("5025.00");
    }

    private static void as(String hora) {
        RelogioDeTeste.UNICO.parar(instante(hora));
    }

    private static Instant instante(String hora) {
        return LocalDate.of(2027, 3, 13).atTime(LocalTime.parse(hora)).atZone(ZoneId.of("America/Sao_Paulo"))
                .toInstant();
    }
}
