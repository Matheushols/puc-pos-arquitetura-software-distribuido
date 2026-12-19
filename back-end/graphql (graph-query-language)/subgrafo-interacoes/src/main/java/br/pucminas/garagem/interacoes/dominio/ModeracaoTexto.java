package br.pucminas.garagem.interacoes.dominio;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/** RN11: questions are public, so they have no contact data and no forbidden words. */
public final class ModeracaoTexto {

    private static final int TAMANHO_MAXIMO = 500;
    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+\\s*(@|\\(at\\)|\\[at\\])\\s*[\\w-]+(\\.[\\w-]+)+",
            Pattern.CASE_INSENSITIVE);
    /** Ten digits or more, however they are separated: no price, mileage or year has that many. */
    private static final Pattern TELEFONE_COM_DDD = Pattern.compile("(?:\\d[\\s().+-]*){10,}");
    private static final Pattern CELULAR = Pattern.compile("(?<!\\d)9\\d{4}[\\s.-]?\\d{4}(?!\\d)");
    private static final Pattern FIXO = Pattern.compile("(?<![\\d-])(?!(?:19|20)\\d{2}-)[2-5]\\d{3}-\\d{4}(?![\\d-])");
    private static final Pattern ACENTOS = Pattern.compile("\\p{M}+");
    private static final Pattern SEPARADOR_DE_PALAVRAS = Pattern.compile("[^\\p{L}\\d]+");

    private final Set<String> palavrasProibidas;

    public ModeracaoTexto(Set<String> palavrasProibidas) {
        this.palavrasProibidas = Set.copyOf(palavrasProibidas);
    }

    public Optional<Violacao> avaliar(String campo, String texto) {
        if (texto.isBlank() || texto.length() > TAMANHO_MAXIMO) {
            return recusar(campo, "Escreva um texto de até " + TAMANHO_MAXIMO + " caracteres");
        }
        if (temContato(texto)) {
            return recusar(campo, "Não inclua telefone nem e-mail: a conversa fica na plataforma");
        }
        if (temPalavraProibida(texto)) {
            return recusar(campo, "O texto tem palavras não permitidas");
        }
        return Optional.empty();
    }

    private static boolean temContato(String texto) {
        return EMAIL.matcher(texto).find() || TELEFONE_COM_DDD.matcher(texto).find()
                || CELULAR.matcher(texto).find() || FIXO.matcher(texto).find();
    }

    private boolean temPalavraProibida(String texto) {
        String semAcentos = ACENTOS.matcher(Normalizer.normalize(texto, Normalizer.Form.NFD)).replaceAll("");
        return Arrays.stream(SEPARADOR_DE_PALAVRAS.split(semAcentos.toLowerCase(Locale.ROOT)))
                .anyMatch(palavrasProibidas::contains);
    }

    private static Optional<Violacao> recusar(String campo, String mensagem) {
        return Optional.of(Violacao.em(campo, CodigoErro.TEXTO_NAO_PERMITIDO, mensagem));
    }
}
