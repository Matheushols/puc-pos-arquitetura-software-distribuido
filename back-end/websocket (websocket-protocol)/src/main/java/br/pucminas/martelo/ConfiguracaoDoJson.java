package br.pucminas.martelo;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.boot.jackson.JsonComponent;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;

@JsonComponent
class ConfiguracaoDoJson {

    /** Money travels as text, so JavaScript never rounds it (section 8.1). */
    static class DinheiroComoTexto extends JsonSerializer<BigDecimal> {

        @Override
        public void serialize(BigDecimal valor, JsonGenerator json, SerializerProvider provedor) throws IOException {
            json.writeString(valor.setScale(Math.max(2, valor.scale()), RoundingMode.UNNECESSARY)
                    .toPlainString());
        }
    }
}
