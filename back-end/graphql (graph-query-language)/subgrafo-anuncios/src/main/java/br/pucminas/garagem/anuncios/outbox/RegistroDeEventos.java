package br.pucminas.garagem.anuncios.outbox;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import br.pucminas.garagem.anuncios.dominio.Anuncio;
import br.pucminas.garagem.anuncios.dominio.Eventos;

/** Writes the event in the same transaction as the change: either both happen or neither does. */
@Component
class RegistroDeEventos implements Eventos {

    private final JdbcClient jdbc;
    private final ObjectMapper json;

    RegistroDeEventos(JdbcClient jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public void publicado(Anuncio anuncio, Instant quando) {
        registrar("ANUNCIO_PUBLICADO", anuncio, estado(anuncio), quando);
    }

    @Override
    public void precoAlterado(Anuncio anuncio, BigDecimal precoAnterior, Instant quando) {
        Map<String, String> dados = estado(anuncio);
        dados.put("precoAnterior", precoAnterior.toPlainString());
        registrar("PRECO_ALTERADO", anuncio, dados, quando);
    }

    @Override
    public void statusAlterado(Anuncio anuncio, Instant quando) {
        registrar("STATUS_ALTERADO", anuncio, estado(anuncio), quando);
    }

    /** Every event carries the whole state the consumer keeps, so any of them can rebuild it. */
    private static Map<String, String> estado(Anuncio anuncio) {
        Map<String, String> dados = new LinkedHashMap<>();
        dados.put("vendedorId", anuncio.vendedorId().toString());
        dados.put("preco", anuncio.preco().toPlainString());
        dados.put("status", anuncio.status().name());
        return dados;
    }

    private void registrar(String tipo, Anuncio anuncio, Map<String, String> dados, Instant quando) {
        jdbc.sql("""
                INSERT INTO outbox (anuncio_id, tipo, dados, criado_em)
                VALUES (:anuncio, :tipo, :dados::jsonb, :quando)
                """)
                .param("anuncio", anuncio.id()).param("tipo", tipo).param("dados", escrever(dados))
                .param("quando", quando.atOffset(ZoneOffset.UTC)).update();
    }

    private String escrever(Map<String, String> dados) {
        try {
            return json.writeValueAsString(dados);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
