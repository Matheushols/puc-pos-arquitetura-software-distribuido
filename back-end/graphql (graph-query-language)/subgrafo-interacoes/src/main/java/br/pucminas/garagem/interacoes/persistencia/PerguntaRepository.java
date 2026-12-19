package br.pucminas.garagem.interacoes.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.pucminas.garagem.interacoes.dominio.Pergunta;
import br.pucminas.garagem.interacoes.dominio.Perguntas;
import br.pucminas.garagem.plataforma.paginacao.Pagina;

@Repository
class PerguntaRepository implements Perguntas {

    private static final String COLUNAS = "id, anuncio_id, comprador_id, texto, resposta, criada_em";

    private final JdbcClient jdbc;

    PerguntaRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void incluir(Pergunta pergunta) {
        jdbc.sql("""
                INSERT INTO pergunta (id, anuncio_id, comprador_id, texto, criada_em)
                VALUES (:id, :anuncio, :comprador, :texto, :criada)
                """)
                .param("id", pergunta.id()).param("anuncio", pergunta.anuncioId())
                .param("comprador", pergunta.compradorId()).param("texto", pergunta.texto())
                .param("criada", Colunas.noBanco(pergunta.criadaEm())).update();
    }

    @Override
    public Optional<Pergunta> travar(UUID id) {
        return jdbc.sql("SELECT " + COLUNAS + " FROM pergunta WHERE id = :id FOR UPDATE")
                .param("id", id).query(PerguntaRepository::ler).optional();
    }

    @Override
    public void responder(UUID id, String resposta) {
        jdbc.sql("UPDATE pergunta SET resposta = :resposta WHERE id = :id")
                .param("resposta", resposta).param("id", id).update();
    }

    @Override
    public Map<UUID, List<Pergunta>> dosAnuncios(Collection<UUID> anuncios, Pagina pagina) {
        String depois = pagina.depoisDe() == null ? "" : "AND (criada_em, id) < (:instanteDoCursor, :idDoCursor)";
        return Colunas.comCursor(jdbc.sql("""
                SELECT %s FROM (
                    SELECT pergunta.*, row_number() OVER (PARTITION BY anuncio_id
                                                          ORDER BY criada_em DESC, id DESC) AS posicao
                    FROM pergunta WHERE anuncio_id IN (:ids) %s
                ) AS numeradas WHERE posicao <= :limite ORDER BY criada_em DESC, id DESC
                """.formatted(COLUNAS, depois)).param("ids", anuncios).param("limite", pagina.limite()), pagina)
                .query(PerguntaRepository::ler).list().stream()
                .collect(Collectors.groupingBy(Pergunta::anuncioId));
    }

    @Override
    public Map<UUID, Integer> totais(Collection<UUID> anuncios) {
        return Colunas.totaisPorAnuncio(jdbc, "pergunta", anuncios);
    }

    private static Pergunta ler(ResultSet linha, int numero) throws SQLException {
        return new Pergunta(Colunas.uuid(linha, "id"), Colunas.uuid(linha, "anuncio_id"),
                Colunas.uuid(linha, "comprador_id"), linha.getString("texto"), linha.getString("resposta"),
                Colunas.instante(linha, "criada_em"));
    }
}
