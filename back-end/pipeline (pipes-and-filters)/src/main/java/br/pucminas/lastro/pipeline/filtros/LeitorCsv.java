package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.dominio.FormatoExtrato;
import br.pucminas.lastro.pipeline.mensagens.LancamentoBruto;
import br.pucminas.lastro.pipeline.nucleo.Saida;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.util.List;

/**
 * Producer for CSV statements, read with the account's layout. The CSV has no transaction id and
 * no declared period: the deduplicator falls back to a hash of the entry (RN10) and the validator
 * skips the period check.
 */
public final class LeitorCsv implements LeitorExtrato {

    private final LayoutDoArquivo layout;
    private final List<CSVRecord> registros;
    private final CabecalhoExtrato cabecalho;

    public LeitorCsv(byte[] conteudo, LayoutDoArquivo layout, int maxLancamentos) {
        this.layout = layout;
        List<CSVRecord> todos = ler(new String(conteudo, layout.codificacao()).replaceFirst("^\uFEFF", ""), layout);
        this.registros = todos.subList(Math.min(layout.linhasIgnoradas(), todos.size()), todos.size());
        if (registros.size() > maxLancamentos) {
            throw new ExtratoGrandeDemaisException(registros.size(), maxLancamentos);
        }
        this.cabecalho = new CabecalhoExtrato(FormatoExtrato.CSV, null, null, registros.size(), layout.formatoData());
    }

    @Override
    public CabecalhoExtrato cabecalho() {
        return cabecalho;
    }

    @Override
    public void produzir(Saida<LancamentoBruto> saida) {
        for (CSVRecord registro : registros) {
            saida.emitir(new LancamentoBruto((int) registro.getRecordNumber(), coluna(registro, layout.colunaData()),
                    coluna(registro, layout.colunaValor()), coluna(registro, layout.colunaHistorico()), null,
                    String.join(String.valueOf(layout.separador()), registro.values())));
        }
    }

    /** A short line yields null fields; the normalizer and the validator send it to the quarantine. */
    private static String coluna(CSVRecord registro, int posicao) {
        return posicao <= registro.size() ? registro.get(posicao - 1) : null;
    }

    private static List<CSVRecord> ler(String texto, LayoutDoArquivo layout) {
        CSVFormat formato = CSVFormat.DEFAULT.builder()
                .setDelimiter(layout.separador())
                .setIgnoreEmptyLines(true)
                .setTrim(true)
                .get();
        try (CSVParser parser = CSVParser.parse(new StringReader(texto), formato)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException | IllegalStateException e) {
            throw new ExtratoInvalidoException("O CSV não pôde ser lido com o layout da conta.", e);
        }
    }
}
