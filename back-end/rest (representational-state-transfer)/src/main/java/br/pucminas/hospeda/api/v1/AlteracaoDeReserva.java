package br.pucminas.hospeda.api.v1;

import br.pucminas.hospeda.dominio.AlteracaoNaoPermitida;
import br.pucminas.hospeda.dominio.Hospede;
import br.pucminas.hospeda.dominio.RequisicaoInvalida;
import com.fasterxml.jackson.databind.JsonNode;

import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.Iterator;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

/**
 * Reads a PATCH body as a JSON Merge Patch (RFC 7396) of the booking: {@code {"hospede": {"telefone": "..."}}}.
 * Present fields replace, {@code null} clears an optional field, absent fields stay.
 * <ul>
 *   <li>Dates, room type, hotel and guests: 422 {@code alteracao-nao-permitida} (RN07).</li>
 *   <li>Any other field, such as {@code total} or {@code status}: 400 (section 19, API3).</li>
 * </ul>
 */
final class AlteracaoDeReserva {

    private static final Set<String> CAMPOS_IMUTAVEIS = Set.of("chegada", "saida", "tipo", "hotelId", "adultos");
    private static final Set<String> CAMPOS_DO_HOSPEDE =
            Set.of("nome", "email", "telefone", "chegadaPrevista", "observacoes");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private AlteracaoDeReserva() {
    }

    static UnaryOperator<Hospede> ler(JsonNode corpo) {
        if (corpo == null || !corpo.isObject()) {
            throw new RequisicaoInvalida("O corpo precisa ser um objeto JSON, como {\"hospede\": {...}}.");
        }
        recusarCamposProibidos(corpo);
        JsonNode hospede = corpo.get("hospede");
        if (hospede == null) {
            return UnaryOperator.identity();
        }
        if (!hospede.isObject()) {
            throw new RequisicaoInvalida("O campo hospede precisa ser um objeto.");
        }
        recusarCamposDesconhecidos(hospede);
        return atual -> new Hospede(
                hospede.has("nome") ? obrigatorio(hospede, "nome", 120) : atual.nome(),
                hospede.has("email") ? email(hospede) : atual.email(),
                hospede.has("telefone") ? opcional(hospede, "telefone", 30) : atual.telefone(),
                hospede.has("chegadaPrevista") ? horario(hospede) : atual.chegadaPrevista(),
                hospede.has("observacoes") ? opcional(hospede, "observacoes", 500) : atual.observacoes());
    }

    private static void recusarCamposProibidos(JsonNode corpo) {
        Set<String> imutaveis = new TreeSet<>();
        Set<String> desconhecidos = new TreeSet<>();
        for (Iterator<String> nomes = corpo.fieldNames(); nomes.hasNext(); ) {
            String nome = nomes.next();
            if (CAMPOS_IMUTAVEIS.contains(nome)) {
                imutaveis.add(nome);
            } else if (!"hospede".equals(nome)) {
                desconhecidos.add(nome);
            }
        }
        if (!imutaveis.isEmpty()) {
            throw new AlteracaoNaoPermitida(imutaveis);
        }
        if (!desconhecidos.isEmpty()) {
            throw new RequisicaoInvalida("Campos que não podem ser alterados: " + String.join(", ", desconhecidos)
                    + ". Só os dados do hóspede se alteram.");
        }
    }

    private static void recusarCamposDesconhecidos(JsonNode hospede) {
        Set<String> desconhecidos = new TreeSet<>();
        hospede.fieldNames().forEachRemaining(nome -> {
            if (!CAMPOS_DO_HOSPEDE.contains(nome)) {
                desconhecidos.add(nome);
            }
        });
        if (!desconhecidos.isEmpty()) {
            throw new RequisicaoInvalida("Campos desconhecidos em hospede: " + String.join(", ", desconhecidos) + ".");
        }
    }

    private static String obrigatorio(JsonNode hospede, String campo, int maximo) {
        String valor = opcional(hospede, campo, maximo);
        if (valor == null || valor.isBlank()) {
            throw new RequisicaoInvalida("O campo hospede." + campo + " não pode ficar vazio.");
        }
        return valor.trim();
    }

    private static String email(JsonNode hospede) {
        String valor = obrigatorio(hospede, "email", 120);
        if (!EMAIL.matcher(valor).matches()) {
            throw new RequisicaoInvalida("O campo hospede.email não é um e-mail válido.");
        }
        return valor;
    }

    private static String opcional(JsonNode hospede, String campo, int maximo) {
        JsonNode valor = hospede.get(campo);
        if (valor.isNull()) {
            return null;
        }
        if (!valor.isTextual()) {
            throw new RequisicaoInvalida("O campo hospede." + campo + " precisa ser texto.");
        }
        if (valor.asText().length() > maximo) {
            throw new RequisicaoInvalida("O campo hospede.%s tem mais de %d caracteres.".formatted(campo, maximo));
        }
        return valor.asText();
    }

    private static LocalTime horario(JsonNode hospede) {
        String valor = opcional(hospede, "chegadaPrevista", 5);
        try {
            return valor == null ? null : LocalTime.parse(valor);
        } catch (DateTimeParseException e) {
            throw new RequisicaoInvalida("O campo hospede.chegadaPrevista precisa estar no formato HH:mm.");
        }
    }
}
