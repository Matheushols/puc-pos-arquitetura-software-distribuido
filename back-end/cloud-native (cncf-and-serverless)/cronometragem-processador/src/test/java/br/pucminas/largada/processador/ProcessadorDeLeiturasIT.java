package br.pucminas.largada.processador;

import br.pucminas.largada.cronometragem.dados.BancoDaCronometragem;
import br.pucminas.largada.cronometragem.dados.Participante;
import br.pucminas.largada.cronometragem.regras.Ponto;
import br.pucminas.largada.plataforma.eventos.Mensagem;
import br.pucminas.largada.plataforma.teste.Infraestrutura;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class ProcessadorDeLeiturasIT {

    static final List<Ponto> PONTOS = List.of(new Ponto("LARGADA", 0, 0), new Ponto("KM5", 1, 5000), new Ponto("CHEGADA", 2, 10000));

    @DynamicPropertySource
    static void ambiente(DynamicPropertyRegistry registro) {
        Infraestrutura.registrar(registro);
    }

    @Autowired
    ProcessadorDeLeituras processador;
    @Autowired
    BancoDaCronometragem banco;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    ObjectMapper json;

    UUID prova = UUID.randomUUID();
    // The mats send milliseconds.
    Instant largada = Instant.now().minusSeconds(3600).truncatedTo(java.time.temporal.ChronoUnit.MILLIS);

    /** T04: three readings of the same chip in four seconds, one passage, the earliest. */
    @Test
    void leituras_repetidas_viram_uma_passagem_com_o_instante_mais_cedo() throws Exception {
        UUID corredor = preparar(1);
        String chip = chip(1);

        processador.processar(List.of(leitura(chip, "KM5", largada.plusSeconds(1503)),
                leitura(chip, "KM5", largada.plusSeconds(1500)), leitura(chip, "KM5", largada.plusSeconds(1504))));

        List<Map<String, Object>> passagens = jdbc.queryForList("SELECT * FROM passagem WHERE inscricao_id = ?", corredor);
        assertThat(passagens).hasSize(1);
        assertThat(((java.sql.Timestamp) passagens.getFirst().get("instante")).toInstant()).isEqualTo(largada.plusSeconds(1500));
    }

    @Test
    void uma_leitura_mais_cedo_que_chega_depois_corrige_a_passagem() throws Exception {
        UUID corredor = preparar(2);
        processador.processar(List.of(leitura(chip(2), "KM5", largada.plusSeconds(1600))));
        processador.processar(List.of(leitura(chip(2), "KM5", largada.plusSeconds(1590))));

        assertThat(jdbc.queryForObject("SELECT instante FROM passagem WHERE inscricao_id = ?", java.sql.Timestamp.class, corredor)
                .toInstant()).isEqualTo(largada.plusSeconds(1590));
    }

    @Test
    void calcula_os_tempos_ao_vivo_e_guarda_chip_desconhecido_como_orfa() throws Exception {
        UUID corredor = preparar(3);
        processador.processar(List.of(leitura(chip(3), "LARGADA", largada.plusSeconds(40)),
                leitura(chip(3), "KM5", largada.plusSeconds(1540)), leitura(chip(3), "CHEGADA", largada.plusSeconds(3040)),
                leitura("XXXXXXXX-99999", "CHEGADA", largada.plusSeconds(3000)),
                leitura(chip(3), "LARGADA", largada.minusSeconds(600))));

        Map<String, Object> resultado = jdbc.queryForMap("SELECT * FROM resultado WHERE inscricao_id = ?", corredor);
        assertThat(resultado.get("status")).isEqualTo("EXTRAOFICIAL");
        assertThat(resultado.get("tempo_bruto_ms")).isEqualTo(3_040_000);
        assertThat(resultado.get("tempo_liquido_ms")).isEqualTo(3_000_000);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM leitura_orfa WHERE prova_id = ?", Long.class, prova)).isEqualTo(1);
    }

    @Test
    void lote_grande_de_varios_corredores_em_uma_transacao() throws Exception {
        List<Mensagem> lote = new ArrayList<>();
        for (int numero = 10; numero < 110; numero++) {
            preparar(numero);
            lote.add(leitura(chip(numero), "LARGADA", largada.plusSeconds(numero)));
            lote.add(leitura(chip(numero), "KM5", largada.plusSeconds(1500 + numero)));
        }

        processador.processar(lote);

        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM passagem p JOIN participante pa USING (inscricao_id) WHERE pa.prova_id = ?""",
                Long.class, prova)).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM resultado WHERE prova_id = ? AND status = 'EM_PROVA'",
                Long.class, prova)).isEqualTo(100);
    }

    private UUID preparar(int numero) {
        banco.guardarProva(prova, "Prova", "BH", largada, PONTOS);
        UUID inscricao = UUID.randomUUID();
        banco.guardarParticipante(new Participante(inscricao, prova, numero, chip(numero), "GERAL", "cifrado", true));
        return inscricao;
    }

    private String chip(int numero) {
        return "%s-%05d".formatted(prova.toString().substring(0, 8).toUpperCase(), numero);
    }

    private Mensagem leitura(String chip, String ponto, Instant instante) throws Exception {
        byte[] corpo = json.writeValueAsBytes(new Leitura(prova, chip, ponto, instante, "tapete-" + ponto, Instant.now()));
        return new Mensagem("leituras." + prova + "." + ponto, UUID.randomUUID().toString(), corpo, Instant.now(), 1, json);
    }
}
