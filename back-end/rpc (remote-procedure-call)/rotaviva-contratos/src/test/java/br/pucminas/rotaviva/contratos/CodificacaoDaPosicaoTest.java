package br.pucminas.rotaviva.contratos;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import br.pucminas.rotaviva.telemetria.v1.Posicao;

/** Section 11.1: the same position as Protobuf and as JSON (T01). */
class CodificacaoDaPosicaoTest {

    private static final Posicao POSICAO_EM_CONTAGEM = Posicao.newBuilder()
            .setVeiculoId(1042)
            .setInstanteMs(Instant.parse("2027-03-15T09:12:30Z").toEpochMilli())
            .setLatitudeE6(-19_931_234)
            .setLongitudeE6(-44_053_210)
            .setVelocidadeKmh(78)
            .setRumoGraus(112)
            .setIgnicao(true)
            .setOdometroM(452_318_900)
            .build();

    @Test
    void posicaoDoRastreadorOcupaTrintaEDoisBytes() {
        assertThat(POSICAO_EM_CONTAGEM.getSerializedSize()).isEqualTo(32);
    }

    @Test
    void cadaCampoOcupaOsBytesDaTabela() {
        assertThat(tamanho(Posicao.newBuilder().setVeiculoId(1042))).isEqualTo(3);
        assertThat(tamanho(Posicao.newBuilder().setInstanteMs(1_805_101_950_000L))).isEqualTo(7);
        assertThat(tamanho(Posicao.newBuilder().setLatitudeE6(-19_931_234))).isEqualTo(5);
        assertThat(tamanho(Posicao.newBuilder().setLongitudeE6(-44_053_210))).isEqualTo(5);
        assertThat(tamanho(Posicao.newBuilder().setVelocidadeKmh(78))).isEqualTo(2);
        assertThat(tamanho(Posicao.newBuilder().setRumoGraus(112))).isEqualTo(2);
        assertThat(tamanho(Posicao.newBuilder().setIgnicao(true))).isEqualTo(2);
        assertThat(tamanho(Posicao.newBuilder().setOdometroM(452_318_900))).isEqualTo(6);
    }

    @Test
    void semZigzagUmaLatitudeNegativaOcuparia10BytesDeValor() {
        int comoInt32 = com.google.protobuf.CodedOutputStream.computeInt32SizeNoTag(-19_931_234);
        int comoSint32 = com.google.protobuf.CodedOutputStream.computeSInt32SizeNoTag(-19_931_234);

        assertThat(comoInt32).isEqualTo(10);
        assertThat(comoSint32).isEqualTo(4);
    }

    @Test
    void oMesmoConteudoEmJsonOcupa172Bytes() {
        String json = "{\"veiculoId\":1042,\"instante\":\"2027-03-15T09:12:30.000Z\",\"latitude\":-19.931234,"
                + "\"longitude\":-44.05321,\"velocidadeKmh\":78,\"rumoGraus\":112,\"ignicao\":true,"
                + "\"odometroM\":452318900}";

        assertThat(json.getBytes(StandardCharsets.UTF_8)).hasSize(172);
    }

    @Test
    void campoPreenchidoPelaIngestaoNaoPesaNoQueORastreadorEnvia() {
        assertThat(POSICAO_EM_CONTAGEM.hasField(
                Posicao.getDescriptor().findFieldByName("recebida_ms"))).isFalse();
        assertThat(Posicao.getDescriptor().findFieldByNumber(9)).isNull();
    }

    private static int tamanho(Posicao.Builder umCampo) {
        return umCampo.build().getSerializedSize();
    }
}
