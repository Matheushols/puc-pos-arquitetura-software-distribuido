package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.dominio.FormatoExtrato;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class DetectorFormatoTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "'OFXHEADER:100 DATA:OFXSGML'                          | OFX_1",
            "'<?xml version=\"1.0\"?><?OFX OFXHEADER=\"200\"?><OFX>' | OFX_2",
            "'<?xml version=\"1.0\"?><ofx></ofx>'                    | OFX_2",
            "'<?xml version=\"1.0\"?><html></html>'                  | CSV",
            "'data;valor;historico'                                  | CSV"
    })
    void detectaPeloConteudoENaoPelaExtensao(String inicio, FormatoExtrato esperado) {
        assertThat(DetectorFormato.detectar(inicio.getBytes(StandardCharsets.UTF_8))).isEqualTo(esperado);
    }

    @Test
    void ignoraBomEEspacosNoInicio() {
        byte[] comBom = "\uFEFF \r\nOFXHEADER:100".getBytes(StandardCharsets.UTF_8);

        assertThat(DetectorFormato.detectar(comBom)).isEqualTo(FormatoExtrato.OFX_1);
    }
}
