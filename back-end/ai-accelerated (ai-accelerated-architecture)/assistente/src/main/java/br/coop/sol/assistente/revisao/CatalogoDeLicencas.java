package br.coop.sol.assistente.revisao;

import br.coop.sol.assistente.documentos.PastaDeDocumentos;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** docs/licencas.yaml: what is allowed, with the licence, and what was already refused, with the reason. */
@JsonIgnoreProperties(ignoreUnknown = true)
record CatalogoDeLicencas(List<Ferramenta> ferramentas, List<Ferramenta> vedadas, List<Ferramenta> modelos,
                         @JsonProperty("termos-genericos") List<String> termosGenericos) {

    static final String CAMINHO = "docs/licencas.yaml";

    private static final YAMLMapper YAML = new YAMLMapper();

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Ferramenta(String nome, List<String> apelidos, String licenca, String motivo) {

        Stream<String> nomes() {
            return Stream.concat(Stream.of(nome), apelidos == null ? Stream.empty() : apelidos.stream());
        }

        boolean citadaEm(String texto) {
            return nomes().anyMatch(citado -> Pattern.compile(
                    "(?iu)(?<![\\p{L}\\d])" + Pattern.quote(citado) + "(?![\\p{L}\\d])").matcher(texto).find());
        }
    }

    static CatalogoDeLicencas ler(PastaDeDocumentos pasta) {
        try {
            return YAML.readValue(pasta.ler(CAMINHO), CatalogoDeLicencas.class);
        } catch (JsonProcessingException erro) {
            throw new IllegalStateException(CAMINHO + " inválido: " + erro.getOriginalMessage(), erro);
        }
    }

    List<Ferramenta> permitidasCitadas(String texto) {
        return Stream.concat(ferramentas.stream(), modelos.stream()).filter(f -> f.citadaEm(texto)).toList();
    }

    List<Ferramenta> vedadasCitadas(String texto) {
        return vedadas.stream().filter(f -> f.citadaEm(texto)).toList();
    }

    boolean conhece(String palavra) {
        Stream<String> nomes = Stream.of(ferramentas, vedadas, modelos).flatMap(List::stream).flatMap(Ferramenta::nomes);
        return Stream.concat(nomes, termosGenericos.stream())
                .flatMap(nome -> Stream.of(nome.split("\\s+"))).anyMatch(palavra::equalsIgnoreCase);
    }
}
