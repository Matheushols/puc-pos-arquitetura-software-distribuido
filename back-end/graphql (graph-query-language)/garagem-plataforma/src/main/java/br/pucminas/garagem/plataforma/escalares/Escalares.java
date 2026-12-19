package br.pucminas.garagem.plataforma.escalares;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.function.Function;
import java.util.regex.Pattern;

import graphql.GraphQLContext;
import graphql.execution.CoercedVariables;
import graphql.language.StringValue;
import graphql.language.Value;
import graphql.schema.Coercing;
import graphql.schema.CoercingParseLiteralException;
import graphql.schema.CoercingParseValueException;
import graphql.schema.CoercingSerializeException;
import graphql.schema.GraphQLScalarType;

/** The scalars of section 8: both travel as strings, so no client rounds money in floating point. */
public final class Escalares {

    private static final Pattern DINHEIRO_VALIDO = Pattern.compile("\\d{1,12}(\\.\\d{1,2})?");

    public static final GraphQLScalarType DINHEIRO = GraphQLScalarType.newScalar()
            .name("Dinheiro")
            .description("Decimal com 2 casas, em reais, como texto: \"68900.00\"")
            .coercing(new EscalarDeTexto<>(Escalares::lerDinheiro, Escalares::escreverDinheiro,
                    "um valor em reais como texto, por exemplo \"68900.00\""))
            .build();

    public static final GraphQLScalarType DATE_TIME = GraphQLScalarType.newScalar()
            .name("DateTime")
            .description("Instante em UTC, no formato ISO 8601")
            .coercing(new EscalarDeTexto<>(Escalares::lerInstante, Object::toString,
                    "um instante ISO 8601, por exemplo \"2027-03-06T13:15:01Z\""))
            .build();

    private Escalares() {
    }

    private static BigDecimal lerDinheiro(String texto) {
        if (!DINHEIRO_VALIDO.matcher(texto).matches()) {
            throw new IllegalArgumentException(texto);
        }
        return new BigDecimal(texto).setScale(2, RoundingMode.UNNECESSARY);
    }

    private static String escreverDinheiro(Object valor) {
        if (valor instanceof BigDecimal decimal) {
            return decimal.setScale(2, RoundingMode.HALF_EVEN).toPlainString();
        }
        throw new IllegalArgumentException("Dinheiro precisa ser BigDecimal");
    }

    private static Instant lerInstante(String texto) {
        try {
            return OffsetDateTime.parse(texto).toInstant();
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(texto, e);
        }
    }

    private record EscalarDeTexto<T>(Function<String, T> leitura, Function<Object, String> escrita, String esperado)
            implements Coercing<T, String> {

        @Override
        public String serialize(Object valor, GraphQLContext contexto, Locale idioma) {
            try {
                return escrita.apply(valor);
            } catch (IllegalArgumentException e) {
                throw new CoercingSerializeException(e.getMessage(), e);
            }
        }

        @Override
        public T parseValue(Object valor, GraphQLContext contexto, Locale idioma) {
            try {
                return leitura.apply(exigirTexto(valor));
            } catch (IllegalArgumentException e) {
                throw new CoercingParseValueException("Esperado " + esperado);
            }
        }

        @Override
        public T parseLiteral(Value<?> valor, CoercedVariables variaveis, GraphQLContext contexto, Locale idioma) {
            try {
                return leitura.apply(exigirTexto(valor instanceof StringValue texto ? texto.getValue() : null));
            } catch (IllegalArgumentException e) {
                throw new CoercingParseLiteralException("Esperado " + esperado);
            }
        }

        @Override
        public Value<?> valueToLiteral(Object valor, GraphQLContext contexto, Locale idioma) {
            return StringValue.of(valor instanceof String texto ? texto : serialize(valor, contexto, idioma));
        }

        private static String exigirTexto(Object valor) {
            if (valor instanceof String texto) {
                return texto;
            }
            throw new IllegalArgumentException("não é texto");
        }
    }
}
