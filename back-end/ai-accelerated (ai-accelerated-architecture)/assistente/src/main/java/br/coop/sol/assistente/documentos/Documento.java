package br.coop.sol.assistente.documentos;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;

import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A Markdown file of docs/, with the header of section 15.2 apart from the text. */
public record Documento(String caminho, Map<String, Object> cabecalho, String corpo) {

    private static final Pattern CABECALHO = Pattern.compile("\\A---\\n(.*?)\\n---\\n", Pattern.DOTALL);
    private static final Pattern TITULO = Pattern.compile("(?m)^# (.+)$");
    private static final YAMLMapper YAML = new YAMLMapper();

    @SuppressWarnings("unchecked")
    public static Documento ler(String caminho, String conteudo) {
        String texto = conteudo.replace("\r\n", "\n");
        Matcher cabecalho = CABECALHO.matcher(texto);
        if (!cabecalho.find()) {
            return new Documento(caminho, Map.of(), texto);
        }
        try {
            Map<String, Object> campos = YAML.readValue(cabecalho.group(1), Map.class);
            return new Documento(caminho, campos == null ? Map.of() : campos, texto.substring(cabecalho.end()));
        } catch (JsonProcessingException erro) {
            throw new IllegalArgumentException("Cabeçalho inválido em " + caminho + ": " + erro.getOriginalMessage());
        }
    }

    public String titulo() {
        Matcher titulo = TITULO.matcher(corpo);
        return titulo.find() ? titulo.group(1).strip() : caminho;
    }

    /** Section 6.4: the level of trust, or empty when the header does not say. */
    public Optional<Rotulo> rotulo() {
        return Optional.ofNullable(cabecalho.get("origem")).map(Object::toString).flatMap(Rotulo::doTexto);
    }

    public boolean informa(String campo) {
        Object valor = cabecalho.get(campo);
        return valor != null && !valor.toString().isBlank() && !valor.toString().equals("[]");
    }
}
