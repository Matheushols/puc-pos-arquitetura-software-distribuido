package br.pucminas.despacha.spi;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Reads typed values from the {@code Map<String, String>} configuration, failing with a
 * {@link ConfiguracaoInvalidaException} the merchant can understand. Only a convenience: the core never uses it.
 */
public final class LeitorConfiguracao {

    private final Map<String, String> configuracao;

    private LeitorConfiguracao(Map<String, String> configuracao) {
        this.configuracao = configuracao == null ? Map.of() : configuracao;
    }

    public static LeitorConfiguracao de(Map<String, String> configuracao) {
        return new LeitorConfiguracao(configuracao);
    }

    public String texto(String campo) {
        String valor = configuracao.get(campo);
        if (valor == null || valor.isBlank()) {
            throw new ConfiguracaoInvalidaException("O campo " + campo + " é obrigatório.");
        }
        return valor.strip();
    }

    public BigDecimal decimalPositivo(String campo) {
        BigDecimal valor = decimal(campo);
        if (valor.signum() <= 0) {
            throw new ConfiguracaoInvalidaException("O campo " + campo + " precisa ser maior que zero.");
        }
        return valor;
    }

    public BigDecimal decimal(String campo) {
        String texto = texto(campo);
        try {
            return new BigDecimal(texto);
        } catch (NumberFormatException e) {
            throw new ConfiguracaoInvalidaException("O campo " + campo + " precisa ser um número, como 18.00.");
        }
    }

    /** Values separated by the given separator, trimmed, without empty items. */
    public List<String> lista(String campo, String separador) {
        return Arrays.stream(texto(campo).split(Pattern.quote(separador)))
                .map(String::strip)
                .filter(item -> !item.isEmpty())
                .toList();
    }

    public List<BigDecimal> decimais(String campo, String separador, int quantidade) {
        List<String> itens = lista(campo, separador);
        if (itens.size() != quantidade) {
            throw new ConfiguracaoInvalidaException(
                    "O campo %s precisa ter %d valores separados por '%s'.".formatted(campo, quantidade, separador));
        }
        try {
            List<BigDecimal> valores = itens.stream().map(BigDecimal::new).toList();
            if (valores.stream().anyMatch(valor -> valor.signum() < 0)) {
                throw new ConfiguracaoInvalidaException("O campo " + campo + " não aceita valores negativos.");
            }
            return valores;
        } catch (NumberFormatException e) {
            throw new ConfiguracaoInvalidaException("O campo " + campo + " só aceita números, como 15.90.");
        }
    }
}
