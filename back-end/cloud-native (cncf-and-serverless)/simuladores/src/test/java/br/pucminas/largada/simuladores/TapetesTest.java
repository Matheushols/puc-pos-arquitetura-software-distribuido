package br.pucminas.largada.simuladores;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TapetesTest {

    @Test
    void distribui_os_corredores_entre_as_categorias() throws Exception {
        JsonNode categorias = Api.JSON.readTree("""
                [{"nome":"M","peitoDe":1,"peitoAte":3},{"nome":"F","peitoDe":5001,"peitoAte":6000}]""");

        assertThat(Tapetes.numeros(categorias, 6)).containsExactly(1, 5001, 2, 5002, 3, 5003);
        assertThat(Tapetes.numeros(categorias, 8)).containsExactly(1, 5001, 2, 5002, 3, 5003, 5004, 5005);
    }

    @Test
    void usa_o_mesmo_chip_que_inscricoes() {
        assertThat(Tapetes.chip(UUID.fromString("0a1b2c3d-0000-0000-0000-000000000000"), 42)).isEqualTo("0A1B2C3D-00042");
    }
}
