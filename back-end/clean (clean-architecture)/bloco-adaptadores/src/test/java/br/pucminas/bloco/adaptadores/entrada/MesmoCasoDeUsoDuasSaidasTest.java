package br.pucminas.bloco.adaptadores.entrada;

import br.pucminas.bloco.adaptadores.entrada.cli.ApresentadorFechamentoTexto;
import br.pucminas.bloco.adaptadores.entrada.rest.ApresentadorFechamentoJson;
import br.pucminas.bloco.adaptadores.entrada.rest.ApresentadorFechamentoJson.FechamentoJson;
import br.pucminas.bloco.casosdeuso.fechamento.PedidoFechamento;
import br.pucminas.bloco.casosdeuso.memoria.Cenario;
import org.junit.jupiter.api.Test;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigDecimal;

import static br.pucminas.bloco.casosdeuso.memoria.Cenario.DEZEMBRO;
import static br.pucminas.bloco.casosdeuso.memoria.Cenario.IPE;
import static br.pucminas.bloco.casosdeuso.memoria.Cenario.SINDICO;
import static org.assertj.core.api.Assertions.assertThat;

/** T19: the same use case with a JSON presenter and with a text presenter shows the same values. */
class MesmoCasoDeUsoDuasSaidasTest {

    @Test
    void t19MesmosValoresEmJsonEEmTexto() {
        var json = new ApresentadorFechamentoJson();
        var texto = new StringWriter();
        var apresentadorTexto = new ApresentadorFechamentoTexto(new PrintWriter(texto), new PrintWriter(texto));

        new Cenario().fecharMesERatear().executar(new PedidoFechamento(SINDICO, IPE, DEZEMBRO), json);
        new Cenario().fecharMesERatear().executar(new PedidoFechamento(SINDICO, IPE, DEZEMBRO), apresentadorTexto);

        FechamentoJson modelo = json.modelo();
        assertThat(modelo.totalRateado()).isEqualTo(new BigDecimal("20460.00"));
        assertThat(modelo.sobraParaFundo()).isEqualTo(new BigDecimal("0.12"));
        assertThat(modelo.cotas()).extracting(ApresentadorFechamentoJson.CotaJson::valor)
                .containsOnly(new BigDecimal("730.72"), new BigDecimal("1461.43"));
        assertThat(texto.toString())
                .contains(FormatoBrasileiro.numero(modelo.totalRateado()))
                .contains(FormatoBrasileiro.numero(modelo.sobraParaFundo()))
                .contains("R$   " + FormatoBrasileiro.numero(new BigDecimal("730.72")))
                .contains("R$ " + FormatoBrasileiro.numero(new BigDecimal("1461.43")));
        assertThat(json.resposta().getStatusCode().value()).isEqualTo(201);
        assertThat(apresentadorTexto.codigoDeSaida()).isZero();
    }
}
