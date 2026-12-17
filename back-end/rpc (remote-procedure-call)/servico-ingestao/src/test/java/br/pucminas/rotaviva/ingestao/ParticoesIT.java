package br.pucminas.rotaviva.ingestao;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import br.pucminas.rotaviva.ingestao.persistencia.ParticoesDePosicao;

/** POSICAO partitioned by month, with 13 months of retention (sections 8.5, 11.3 and 18). */
class ParticoesIT extends TesteDaIngestao {

    @Autowired
    ParticoesDePosicao particoes;

    @Test
    void posicaoDeMarcoDe2027CaiNaParticaoDoMes() throws Exception {
        enviarComoRastreador(CAMINHAO, List.of(posicao(CAMINHAO, SAIDA_DE_CONTAGEM)));

        String particao = jdbc.sql("SELECT tableoid::regclass::text FROM posicao WHERE veiculo_id = 1042")
                .query(String.class).single();

        assertThat(particao).isEqualTo("posicao_2027_03");
    }

    @Test
    void mesesAlemDaRetencaoSaoDesanexadosParaArquivo() {
        jdbc.sql("SELECT garantir_particao_do_mes(DATE '2026-01-10')").query(String.class).single();

        particoes.manter();

        List<String> tabelas = jdbc.sql("""
                SELECT tablename FROM pg_tables WHERE schemaname = 'ingestao' AND tablename LIKE '%posicao_2026_01'""")
                .query(String.class).list();
        assertThat(tabelas).containsExactly("arquivo_posicao_2026_01");
    }
}
