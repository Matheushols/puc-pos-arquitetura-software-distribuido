package br.pucminas.largada.provas.dominio;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProvaTest {

    static final Instant ABERTURA = Instant.parse("2027-03-02T13:00:00Z");
    static final Instant LARGADA = Instant.parse("2027-04-25T09:00:00Z");
    static final List<PontoControle> PONTOS = List.of(new PontoControle("LARGADA", 0, 0),
            new PontoControle("KM5", 1, 5000), new PontoControle("CHEGADA", 2, 10000));
    static final List<Categoria> CATEGORIAS = List.of(new Categoria("M", 1, 12000), new Categoria("F", 20001, 32000));
    static final List<Lote> LOTES = List.of(new Lote("1o lote", new BigDecimal("120.00"), null, 6000),
            new Lote("2o lote", new BigDecimal("150.00"), null, null));

    static Prova prova(int vagas, List<Lote> lotes, List<PontoControle> pontos, List<Categoria> categorias) {
        return Prova.rascunho("Corrida da Liberdade", LARGADA, "Belo Horizonte", vagas, ABERTURA, null, lotes, pontos,
                categorias);
    }

    @Test
    void um_rascunho_valido_pode_ser_publicado() {
        Prova publicada = prova(12000, LOTES, PONTOS, CATEGORIAS).publicada();

        assertThat(publicada.status()).isEqualTo(StatusProva.PUBLICADA);
    }

    @Test
    void recusa_menos_de_dois_pontos_ou_distancias_fora_de_ordem() {
        assertThatThrownBy(() -> prova(100, LOTES, PONTOS.subList(0, 1), CATEGORIAS)).isInstanceOf(ProvaInvalidaException.class);
        assertThatThrownBy(() -> prova(100, LOTES, List.of(new PontoControle("A", 0, 0), new PontoControle("B", 1, 5000),
                new PontoControle("C", 2, 4000)), CATEGORIAS)).isInstanceOf(ProvaInvalidaException.class);
    }

    @Test
    void recusa_faixas_de_peito_sobrepostas_ou_menores_que_as_vagas() {
        assertThatThrownBy(() -> prova(100, LOTES, PONTOS, List.of(new Categoria("M", 1, 60), new Categoria("F", 50, 100))))
                .isInstanceOf(ProvaInvalidaException.class);
        assertThatThrownBy(() -> prova(13000, LOTES, PONTOS, CATEGORIAS)).isInstanceOf(ProvaInvalidaException.class);
    }

    @Test
    void o_ultimo_lote_nao_tem_fim() {
        assertThatThrownBy(() -> prova(100, List.of(new Lote("unico", BigDecimal.TEN, null, 50)), PONTOS, CATEGORIAS))
                .isInstanceOf(ProvaInvalidaException.class);
    }

    @Test
    void pre_escala_comeca_dez_minutos_antes_da_abertura_no_horario_de_brasilia() {
        Prova.PreEscala horario = prova(12000, LOTES, PONTOS, CATEGORIAS).preEscala();

        assertThat(horario.inicio()).isEqualTo("50 9 2 3 *");
        assertThat(horario.fim()).isEqualTo("0 11 2 3 *");
    }
}
