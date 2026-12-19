package br.pucminas.garagem.interacoes.eventos;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import br.pucminas.garagem.interacoes.dominio.AlertaDePreco;
import br.pucminas.garagem.interacoes.dominio.Alertas;
import br.pucminas.garagem.interacoes.dominio.AnuncioRef;
import br.pucminas.garagem.interacoes.dominio.AnunciosRef;
import br.pucminas.garagem.interacoes.dominio.Propostas;

/** Applies one event of the Anúncios subgraph in a single transaction, at most once. */
@Component
class ProcessadorDeEventos {

    private static final TypeReference<Map<String, String>> TEXTOS = new TypeReference<>() {
    };

    private final JdbcClient jdbc;
    private final ObjectMapper json;
    private final AnunciosRef anuncios;
    private final Propostas propostas;
    private final Alertas alertas;

    ProcessadorDeEventos(JdbcClient jdbc, ObjectMapper json, AnunciosRef anuncios, Propostas propostas,
            Alertas alertas) {
        this.jdbc = jdbc;
        this.json = json;
        this.anuncios = anuncios;
        this.propostas = propostas;
        this.alertas = alertas;
    }

    /** @return the alerts to deliver now, already saved */
    @Transactional
    public List<AlertaDePreco> processar(Map<String, String> campos) {
        if (!primeiraVez(Long.parseLong(campos.get("eventoId")))) {
            return List.of();
        }
        Map<String, String> dados = ler(campos.get("dados"));
        Instant quando = Instant.parse(campos.get("ocorridoEm"));
        AnuncioRef anuncio = new AnuncioRef(UUID.fromString(campos.get("anuncioId")),
                UUID.fromString(dados.get("vendedorId")), new BigDecimal(dados.get("preco")), dados.get("status"));
        anuncios.guardar(anuncio, quando);
        if (!anuncio.ativo()) {
            propostas.cancelarDoAnuncio(anuncio.id());
        }
        return "PRECO_ALTERADO".equals(campos.get("tipo"))
                ? avisarQueda(anuncio, new BigDecimal(dados.get("precoAnterior")), quando)
                : List.of();
    }

    /** RN10: only drops, and only of an ad that can still be bought. */
    private List<AlertaDePreco> avisarQueda(AnuncioRef anuncio, BigDecimal anterior, Instant quando) {
        if (!anuncio.ativo() || anuncio.precoAtual().compareTo(anterior) >= 0) {
            return List.of();
        }
        return alertas.criar(anuncio.id(), anterior, anuncio.precoAtual(), quando);
    }

    private boolean primeiraVez(long eventoId) {
        return jdbc.sql("INSERT INTO evento_processado (evento_id) VALUES (:id) ON CONFLICT DO NOTHING")
                .param("id", eventoId).update() == 1;
    }

    private Map<String, String> ler(String dados) {
        try {
            return json.readValue(dados, TEXTOS);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("evento ilegível", e);
        }
    }
}
