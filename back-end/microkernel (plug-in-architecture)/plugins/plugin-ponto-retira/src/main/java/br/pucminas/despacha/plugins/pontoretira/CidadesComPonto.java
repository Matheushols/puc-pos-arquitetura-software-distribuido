package br.pucminas.despacha.plugins.pontoretira;

import br.pucminas.despacha.spi.ConfiguracaoInvalidaException;
import br.pucminas.despacha.spi.LeitorConfiguracao;
import br.pucminas.despacha.spi.Local;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Cities with a partner pickup point, configured as {@code Belo Horizonte/MG; Salvador/BA}.
 * Names are compared without accents and case, so "Vitoria/es" matches Vitória, ES.
 */
final class CidadesComPonto {

    static final String CAMPO = "cidadesComPonto";

    private final Set<String> chaves;

    private CidadesComPonto(Set<String> chaves) {
        this.chaves = chaves;
    }

    static CidadesComPonto ler(LeitorConfiguracao leitor) {
        Set<String> chaves = leitor.lista(CAMPO, ";").stream()
                .map(CidadesComPonto::chaveDoItem)
                .collect(Collectors.toUnmodifiableSet());
        return new CidadesComPonto(chaves);
    }

    boolean temPonto(Local destino) {
        return chaves.contains(chave(destino.cidade(), destino.uf()));
    }

    private static String chaveDoItem(String item) {
        String[] partes = item.split("/");
        if (partes.length != 2 || partes[0].isBlank() || partes[1].strip().length() != 2) {
            throw new ConfiguracaoInvalidaException(
                    "Cada cidade de %s precisa estar no formato Cidade/UF, como Belo Horizonte/MG.".formatted(CAMPO));
        }
        return chave(partes[0], partes[1]);
    }

    private static String chave(String cidade, String uf) {
        String semAcento = Normalizer.normalize(cidade.strip(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return (semAcento + "/" + uf.strip()).toUpperCase(Locale.ROOT);
    }
}
