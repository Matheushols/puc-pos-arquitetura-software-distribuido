package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.pipeline.mensagens.LancamentoBruto;
import br.pucminas.lastro.pipeline.mensagens.LancamentoNormalizado;
import br.pucminas.lastro.pipeline.mensagens.Rejeicao;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class NormalizadorTest {

    private final Normalizador ofx = new Normalizador("yyyyMMdd");
    private final Normalizador csv = new Normalizador("dd/MM/yyyy");

    @Test
    void usaSoADataDoDtposted() { // T01
        LancamentoNormalizado normalizado = normalizar(ofx, bruto("20261109100512[-3:BRT]", "1250.00", "PIX"));

        assertThat(normalizado.data()).isEqualTo(LocalDate.of(2026, 11, 9));
    }

    @Test
    void leADataNoFormatoDoLayoutCsv() {
        assertThat(normalizar(csv, bruto("09/11/2026", "10,00", "PIX")).data()).isEqualTo(LocalDate.of(2026, 11, 9));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "1.250,00  | 1250.00", // T02
            "-45.90    | -45.90", // T03
            "1,250.00  | 1250.00",
            "1.250     | 1250.00",
            "R$ 3.480,5| 3480.50",
            "+890      | 890.00",
            "-0,01     | -0.01"
    })
    void converteOValorComDuasCasasESinal(String texto, BigDecimal esperado) {
        BigDecimal valor = normalizar(csv, bruto("09/11/2026", texto, "X")).valor();

        assertThat(valor).isEqualTo(esperado);
        assertThat(valor.scale()).isEqualTo(2);
    }

    @Test
    void normalizaOHistorico() { // T04
        LancamentoNormalizado normalizado = normalizar(ofx, bruto("20261109", "-45.90", "  Tarifa  Pacote   Serviços "));

        assertThat(normalizado.historico()).isEqualTo("  Tarifa  Pacote   Serviços ");
        assertThat(normalizado.historicoNormalizado()).isEqualTo("TARIFA PACOTE SERVICOS");
    }

    @Test
    void tiraOAcentoDoQueOLeitorLeuEm1252() { // T05
        assertThat(normalizar(ofx, bruto("20261111", "890.00", "PIX RECEBIDO PADARIA BOM GRÃO")).historicoNormalizado())
                .isEqualTo("PIX RECEBIDO PADARIA BOM GRAO");
    }

    @Test
    void passaDataAusenteAdianteParaOValidador() {
        assertThat(normalizar(ofx, bruto("  ", "1.00", "X")).data()).isNull();
    }

    @Test
    void desviaValorQueNaoEConvertivel() {
        SaidaEmMemoria<LancamentoNormalizado> saida = new SaidaEmMemoria<>();

        ofx.processar(bruto("20261109", "12a,00", "X"), saida);
        ofx.processar(bruto("20261109", null, "X"), saida);

        assertThat(saida.emitidos).isEmpty();
        assertThat(saida.desviados).extracting(desviado -> ((Rejeicao) desviado).motivo())
                .containsExactly("valor inválido", "valor inválido");
    }

    @Test
    void desviaDataQueNaoEConvertivel() {
        SaidaEmMemoria<LancamentoNormalizado> saida = new SaidaEmMemoria<>();

        csv.processar(bruto("31/02/2026", "1,00", "X"), saida);

        assertThat(saida.desviados).singleElement()
                .isEqualTo(new Rejeicao(7, "linha original", "data inválida"));
    }

    private static LancamentoNormalizado normalizar(Normalizador normalizador, LancamentoBruto bruto) {
        SaidaEmMemoria<LancamentoNormalizado> saida = new SaidaEmMemoria<>();
        normalizador.processar(bruto, saida);
        assertThat(saida.desviados).isEmpty();
        return saida.emitidos.getFirst();
    }

    private static LancamentoBruto bruto(String data, String valor, String historico) {
        return new LancamentoBruto(7, data, valor, historico, null, "linha original");
    }
}
