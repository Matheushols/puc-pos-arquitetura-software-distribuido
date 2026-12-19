package br.pucminas.martelo.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import br.pucminas.martelo.aplicacao.portas.Eventos;
import br.pucminas.martelo.dominio.EventoLote;
import br.pucminas.martelo.dominio.TipoEvento;

@Repository
class EventoLoteRepository implements Eventos {

    private static final TypeReference<Map<String, Object>> DADOS = new TypeReference<>() { };
    private static final String COLUNAS =
            "SELECT e.sequencia, e.tipo, e.dados, e.destinatario, e.dados_reservados, e.instante FROM evento_lote e ";

    private final JdbcClient jdbc;
    private final ObjectMapper json;

    EventoLoteRepository(JdbcClient jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public void incluir(UUID loteId, EventoLote evento) {
        EventoLote.Reservado reservado = evento.reservado();
        jdbc.sql("""
                INSERT INTO evento_lote (lote_id, sequencia, tipo, dados, destinatario, dados_reservados, instante)
                VALUES (:lote, :sequencia, :tipo, :dados::jsonb, :destinatario, :reservados::jsonb, :instante)
                """)
                .param("lote", loteId).param("sequencia", evento.sequencia()).param("tipo", evento.tipo().name())
                .param("dados", escrever(evento.dados()))
                .param("destinatario", reservado == null ? null : reservado.usuarioId())
                .param("reservados", reservado == null ? null : escrever(reservado.dados()))
                .param("instante", Colunas.noBanco(evento.instante())).update();
    }

    @Override
    public List<EventoLote> depoisDe(UUID loteId, long depoisDe, int limite) {
        return jdbc.sql(COLUNAS + "WHERE e.lote_id = :lote AND e.sequencia > :depois ORDER BY e.sequencia LIMIT :limite")
                .param("lote", loteId).param("depois", depoisDe).param("limite", limite).query(this::ler).list();
    }

    @Override
    public List<EventoLote> depoisDe(String leilao, int lote, long depoisDe, int limite) {
        return jdbc.sql(COLUNAS + """
                JOIN lote l ON l.id = e.lote_id JOIN leilao le ON le.id = l.leilao_id
                WHERE le.codigo = :leilao AND l.numero = :numero AND e.sequencia > :depois
                ORDER BY e.sequencia LIMIT :limite
                """).param("leilao", leilao).param("numero", lote).param("depois", depoisDe)
                .param("limite", limite).query(this::ler).list();
    }

    private EventoLote ler(ResultSet linha, int numero) throws SQLException {
        UUID destinatario = Colunas.uuid(linha, "destinatario");
        return new EventoLote(linha.getLong("sequencia"), TipoEvento.valueOf(linha.getString("tipo")),
                Colunas.instante(linha, "instante"), interpretar(linha.getString("dados")),
                destinatario == null ? null
                        : new EventoLote.Reservado(destinatario, interpretar(linha.getString("dados_reservados"))));
    }

    private String escrever(Map<String, Object> dados) {
        try {
            return json.writeValueAsString(dados);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("evento que não vira JSON", e);
        }
    }

    private Map<String, Object> interpretar(String dados) {
        try {
            return json.readValue(dados, DADOS);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("evento gravado com JSON inválido", e);
        }
    }
}
