package br.pucminas.garagem.anuncios.dominio;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/** RN01 to RN04, with no framework. */
public final class RegrasPublicacao {

    public static final int ATIVOS_DO_PARTICULAR = 2;
    public static final int MINIMO_DE_FOTOS = 3;
    public static final int MAXIMO_DE_FOTOS = 20;

    private static final BigDecimal PRECO_MINIMO = new BigDecimal("5000");
    private static final BigDecimal PRECO_MAXIMO = new BigDecimal("5000000");
    private static final int PRIMEIRO_ANO = 1950;
    private static final int TAMANHO_DA_URL = 400;
    private static final Pattern CODIGO_FIPE = Pattern.compile("\\d{6}-\\d");
    /** Both the old format (ABC1234) and the Mercosul one (ABC1D23) end in a digit. */
    private static final Pattern PLACA = Pattern.compile("[A-Z]{3}\\d[A-Z0-9]\\d{2}");

    private RegrasPublicacao() {
    }

    /** RN01: a private seller has at most 2 active ads. Dealers have no limit. */
    public static Optional<Violacao> limite(boolean lojista, int ativos) {
        if (lojista || ativos < ATIVOS_DO_PARTICULAR) {
            return Optional.empty();
        }
        return Optional.of(Violacao.geral(CodigoErro.LIMITE_DE_ANUNCIOS,
                "Vendedor particular pode ter até " + ATIVOS_DO_PARTICULAR + " anúncios ativos"));
    }

    /** RN02. */
    public static Optional<Violacao> preco(String campo, BigDecimal preco) {
        if (preco.compareTo(PRECO_MINIMO) >= 0 && preco.compareTo(PRECO_MAXIMO) <= 0) {
            return Optional.empty();
        }
        return Optional.of(Violacao.em(campo, CodigoErro.PRECO_FORA_DA_FAIXA,
                "O preço precisa ficar entre R$ 5.000 e R$ 5.000.000"));
    }

    /** RN03, upper limit. Too few photos do not refuse the ad: it is saved as a draft. */
    public static Optional<Violacao> fotos(int jaGuardadas, List<String> novas) {
        if (jaGuardadas + novas.size() > MAXIMO_DE_FOTOS) {
            return Optional.of(Violacao.em("fotos", CodigoErro.FOTOS_DEMAIS,
                    "O anúncio pode ter até " + MAXIMO_DE_FOTOS + " fotos"));
        }
        if (!novas.stream().allMatch(RegrasPublicacao::enderecoSeguro)) {
            return Optional.of(invalido("fotos", "Cada foto precisa ser um endereço https"));
        }
        return Optional.empty();
    }

    public static Violacao fotosInsuficientes() {
        return Violacao.em("fotos", CodigoErro.FOTOS_INSUFICIENTES,
                "O anúncio foi salvo como rascunho: são necessárias pelo menos " + MINIMO_DE_FOTOS + " fotos");
    }

    public static List<Violacao> dados(NovoAnuncio novo) {
        List<Violacao> violacoes = new ArrayList<>();
        texto(violacoes, "titulo", novo.titulo(), 120);
        texto(violacoes, "marca", novo.marca(), 40);
        texto(violacoes, "modelo", novo.modelo(), 60);
        texto(violacoes, "cidade", novo.cidade(), 60);
        exigir(violacoes, CODIGO_FIPE.matcher(novo.codigoFipe()).matches(), "codigoFipe",
                "O código FIPE tem o formato 000000-0");
        exigir(violacoes, PLACA.matcher(novo.placa()).matches(), "placa", "Placa inválida");
        exigir(violacoes, novo.ano() >= PRIMEIRO_ANO && novo.ano() <= Year.now().getValue() + 1, "ano",
                "Ano inválido");
        exigir(violacoes, novo.quilometragem() >= 0, "quilometragem", "A quilometragem não pode ser negativa");
        preco("preco", novo.preco()).ifPresent(violacoes::add);
        fotos(0, novo.fotos()).ifPresent(violacoes::add);
        return violacoes;
    }

    /** RN04: the only part of the plate that is ever shown. */
    public static int finalDaPlaca(String placa) {
        return Character.digit(placa.charAt(placa.length() - 1), 10);
    }

    private static void texto(List<Violacao> violacoes, String campo, String valor, int maximo) {
        exigir(violacoes, !valor.isBlank() && valor.length() <= maximo, campo,
                "Preencha com até " + maximo + " caracteres");
    }

    private static void exigir(List<Violacao> violacoes, boolean condicao, String campo, String mensagem) {
        if (!condicao) {
            violacoes.add(invalido(campo, mensagem));
        }
    }

    private static Violacao invalido(String campo, String mensagem) {
        return Violacao.em(campo, CodigoErro.DADOS_INVALIDOS, mensagem);
    }

    private static boolean enderecoSeguro(String url) {
        try {
            URI endereco = URI.create(url);
            return url.length() <= TAMANHO_DA_URL && "https".equals(endereco.getScheme()) && endereco.getHost() != null;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
