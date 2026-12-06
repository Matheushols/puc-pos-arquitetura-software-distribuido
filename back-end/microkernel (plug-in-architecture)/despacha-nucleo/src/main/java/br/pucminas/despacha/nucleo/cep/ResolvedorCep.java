package br.pucminas.despacha.nucleo.cep;

import br.pucminas.despacha.nucleo.erros.CepNaoEncontradoException;
import br.pucminas.despacha.spi.Local;

import java.util.regex.Pattern;

/** RN04 and RN05: the core resolves every ZIP code once, so all plugins see the same destination. */
public class ResolvedorCep {

    private static final Pattern OITO_DIGITOS = Pattern.compile("\\d{8}");

    private final TabelaCep tabela;

    public ResolvedorCep(TabelaCep tabela) {
        this.tabela = tabela;
    }

    public Local resolver(String cep) {
        String normalizado = normalizar(cep);
        CidadeCep cidade = tabela.buscar(normalizado)
                .orElseThrow(() -> new CepNaoEncontradoException("O CEP %s não está em nenhuma faixa conhecida."
                        .formatted(normalizado)));
        return new Local(normalizado, cidade.uf(), cidade.nome(), cidade.capital(), cidade.latitude(), cidade.longitude());
    }

    /** Accepts "30130-000" or "30130000" and returns the 8 digits. */
    public static String normalizar(String cep) {
        String digitos = cep == null ? "" : cep.replace("-", "").strip();
        if (!OITO_DIGITOS.matcher(digitos).matches()) {
            throw new CepNaoEncontradoException("CEP inválido: informe 8 dígitos.");
        }
        return digitos;
    }
}
