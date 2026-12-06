package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.dominio.FormatoExtrato;
import br.pucminas.lastro.pipeline.mensagens.LancamentoBruto;
import br.pucminas.lastro.pipeline.mensagens.LancamentoConciliado;
import br.pucminas.lastro.pipeline.mensagens.Rejeicao;
import br.pucminas.lastro.pipeline.nucleo.Pipeline;
import org.junit.jupiter.api.Test;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

class LeitorCsvTest {

    static final LayoutDoArquivo LAYOUT = new LayoutDoArquivo(';', 1, 1, 2, 3, "dd/MM/yyyy",
            Charset.forName("windows-1252"));

    @Test
    void leOCsvEquivalenteAoExtratoDaSecao14NaCodificacaoDoLayout() {
        LeitorCsv leitor = new LeitorCsv(Extratos.ler("torra-mineira-2026-11-09-a-13.csv"), LAYOUT, 20_000);
        SaidaEmMemoria<LancamentoBruto> saida = new SaidaEmMemoria<>();

        leitor.produzir(saida);

        assertThat(leitor.cabecalho()).isEqualTo(new CabecalhoExtrato(FormatoExtrato.CSV, null, null, 8, "dd/MM/yyyy"));
        assertThat(saida.emitidos).hasSize(8);
        assertThat(saida.emitidos.getFirst()).isEqualTo(new LancamentoBruto(2, "09/11/2026", "1.250,00",
                "PIX RECEBIDO CAFE DO PONTO", null, "09/11/2026;PIX RECEBIDO CAFE DO PONTO;1.250,00"));
        assertThat(saida.emitidos.get(3).historico()).isEqualTo("PIX RECEBIDO PADARIA BOM GRÃO");
    }

    @Test
    void saldoVaiParaAQuarentenaETarifasIguaisEntramAsDuas() { // T07, T10
        String csv = """
                data;historico;valor
                09/11/2026;SALDO DO DIA;18.342,10
                09/11/2026;TARIFA PIX;-5,00
                09/11/2026;TARIFA PIX;-5,00
                09/11/2026;linha curta
                """;
        GravadorQuarentena quarentena = new GravadorQuarentena();
        List<LancamentoConciliado> gravados = new ArrayList<>();
        Gravador gravador = new Gravador(1, lote -> gravados.addAll(lote.lancamentos()));
        LeitorCsv leitor = new LeitorCsv(csv.getBytes(StandardCharsets.UTF_8),
                new LayoutDoArquivo(';', 1, 1, 2, 3, "dd/MM/yyyy", StandardCharsets.UTF_8), 20_000);

        var metricas = Pipeline.comecandoPor(leitor)
                .depois(new Normalizador(leitor.cabecalho().padraoData()))
                .depois(new Validador(null, null))
                .depois(new Deduplicador(1, Set.of()))
                .depois(new Categorizador(List.of(), "A classificar"))
                .depois(new Conciliador(List.of(), ParametrosConciliacao.PADRAO))
                .desviandoPara(quarentena)
                .terminandoEm(gravador)
                .executar();
        gravador.confirmar(quarentena.rejeicoes(), metricas);

        assertThat(quarentena.rejeicoes()).extracting(Rejeicao::linha, Rejeicao::motivo)
                .containsExactly(tuple(2, "linha de saldo"),
                        tuple(5, "valor inválido"));
        assertThat(gravados).extracting(conciliado -> conciliado.lancamento().linha()).containsExactly(3, 4);
    }

    @Test
    void recusaCsvComMaisLancamentosQueOLimite() {
        byte[] csv = Extratos.ler("torra-mineira-2026-11-09-a-13.csv");

        assertThatThrownBy(() -> new LeitorCsv(csv, LAYOUT, 7)).isInstanceOf(ExtratoGrandeDemaisException.class);
    }

    @Test
    void recusaCsvMalFormado() {
        byte[] quebrado = "data;historico;valor\n09/11/2026;\"aspas sem fim;1,00".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> new LeitorCsv(quebrado, LAYOUT, 10)).isInstanceOf(ExtratoInvalidoException.class);
    }
}
