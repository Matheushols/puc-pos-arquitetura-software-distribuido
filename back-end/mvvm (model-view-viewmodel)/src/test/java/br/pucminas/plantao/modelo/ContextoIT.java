package br.pucminas.plantao.modelo;

import br.pucminas.plantao.TesteDeIntegracao;
import br.pucminas.plantao.modelo.dados.ItemTriagem;
import br.pucminas.plantao.modelo.servicos.ConsultasDoPlantao;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

class ContextoIT extends TesteDeIntegracao {

    @Autowired
    ConsultasDoPlantao consultas;

    @Test
    void osPacientesDaSecao16EsperamATriagem() {
        assertThat(consultas.aguardandoTriagem()).extracting(ItemTriagem::senha)
                .containsExactly("P01", "P02", "P03", "P04", "P05", "P06", "P07", "P08", "P09", "P10", "P11");
        assertThat(consultas.aguardandoTriagem()).extracting(ItemTriagem::nomeExibicao)
                .startsWith("Ana S.", "João M.");
        assertThat(consultas.consultorios()).hasSize(2);
    }
}
