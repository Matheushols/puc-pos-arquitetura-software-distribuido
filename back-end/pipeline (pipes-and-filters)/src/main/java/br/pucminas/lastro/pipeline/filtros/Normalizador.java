package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.dominio.TextoExtrato;
import br.pucminas.lastro.pipeline.mensagens.LancamentoBruto;
import br.pucminas.lastro.pipeline.mensagens.LancamentoNormalizado;
import br.pucminas.lastro.pipeline.mensagens.Rejeicao;
import br.pucminas.lastro.pipeline.nucleo.Filtro;
import br.pucminas.lastro.pipeline.nucleo.Saida;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Optional;

/**
 * Transformer: raw text becomes a date, a signed amount and a normalized history (RN05 to RN07).
 * An entry that cannot be converted is diverted to the quarantine. A missing date is passed on as
 * null, so the validator reports it with its own reason.
 */
public final class Normalizador implements Filtro<LancamentoBruto, LancamentoNormalizado> {

    static final String DATA_INVALIDA = "data inválida";
    static final String VALOR_INVALIDO = "valor inválido";

    private final String padraoData;
    private final DateTimeFormatter formato;

    public Normalizador(String padraoData) {
        this.padraoData = padraoData;
        // Strict resolution rejects 31/02 instead of rounding it to 28/02; strict needs "u" for the year.
        this.formato = DateTimeFormatter.ofPattern(padraoData.replace('y', 'u')).withResolverStyle(ResolverStyle.STRICT);
    }

    @Override
    public void processar(LancamentoBruto bruto, Saida<LancamentoNormalizado> saida) {
        Optional<BigDecimal> valor = ConversorValor.converter(bruto.valor());
        if (valor.isEmpty()) {
            saida.desviar(rejeitar(bruto, VALOR_INVALIDO));
            return;
        }
        LocalDate data;
        try {
            data = data(bruto.data());
        } catch (DateTimeParseException e) {
            saida.desviar(rejeitar(bruto, DATA_INVALIDA));
            return;
        }
        saida.emitir(new LancamentoNormalizado(bruto.linha(), data, valor.get(), bruto.historico(),
                TextoExtrato.normalizar(bruto.historico()), bruto.fitid(), bruto.conteudoOriginal(), null));
    }

    /** Only the date part counts: "20261109100512[-3:BRT]" with pattern yyyyMMdd is 2026-11-09. */
    private LocalDate data(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String limpo = texto.strip();
        return LocalDate.parse(limpo.substring(0, Math.min(limpo.length(), padraoData.length())), formato);
    }

    private static Rejeicao rejeitar(LancamentoBruto bruto, String motivo) {
        return new Rejeicao(bruto.linha(), bruto.conteudoOriginal(), motivo);
    }
}
