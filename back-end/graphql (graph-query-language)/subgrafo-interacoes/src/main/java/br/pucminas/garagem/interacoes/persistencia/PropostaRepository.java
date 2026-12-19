package br.pucminas.garagem.interacoes.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.pucminas.garagem.interacoes.dominio.Proposta;
import br.pucminas.garagem.interacoes.dominio.Propostas;
import br.pucminas.garagem.interacoes.dominio.StatusProposta;
import br.pucminas.garagem.plataforma.paginacao.Pagina;

@Repository
class PropostaRepository implements Propostas {

    private static final String SELECT = """
            SELECT id, anuncio_id, comprador_id, valor, valor_contraproposta, status, criada_em, expira_em
            FROM proposta\s""";

    private final JdbcClient jdbc;

    PropostaRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean incluir(Proposta proposta) {
        return jdbc.sql("""
                INSERT INTO proposta (id, anuncio_id, comprador_id, valor, status, criada_em, expira_em)
                VALUES (:id, :anuncio, :comprador, :valor, :status, :criada, :expira)
                ON CONFLICT (anuncio_id, comprador_id) WHERE status IN ('ABERTA', 'CONTRAPROPOSTA') DO NOTHING
                """)
                .param("id", proposta.id()).param("anuncio", proposta.anuncioId())
                .param("comprador", proposta.compradorId()).param("valor", proposta.valor())
                .param("status", proposta.status().name())
                .param("criada", Colunas.noBanco(proposta.criadaEm()))
                .param("expira", Colunas.noBanco(proposta.expiraEm())).update() == 1;
    }

    @Override
    public Optional<Proposta> travar(UUID id) {
        return jdbc.sql(SELECT + "WHERE id = :id FOR UPDATE").param("id", id)
                .query(PropostaRepository::ler).optional();
    }

    @Override
    public void atualizar(Proposta proposta) {
        jdbc.sql("""
                UPDATE proposta SET status = :status, valor_contraproposta = :contraproposta, expira_em = :expira
                WHERE id = :id
                """)
                .param("status", proposta.status().name())
                .param("contraproposta", proposta.valorContraproposta())
                .param("expira", Colunas.noBanco(proposta.expiraEm())).param("id", proposta.id()).update();
    }

    @Override
    public int expirar(Instant agora) {
        return jdbc.sql("""
                UPDATE proposta SET status = 'EXPIRADA'
                WHERE status IN ('ABERTA', 'CONTRAPROPOSTA') AND expira_em <= :agora
                """).param("agora", Colunas.noBanco(agora)).update();
    }

    @Override
    public void cancelarDoAnuncio(UUID anuncioId) {
        jdbc.sql("""
                UPDATE proposta SET status = 'CANCELADA'
                WHERE anuncio_id = :anuncio AND status IN ('ABERTA', 'CONTRAPROPOSTA')
                """).param("anuncio", anuncioId).update();
    }

    @Override
    public Map<UUID, List<Proposta>> dosAnuncios(Collection<UUID> anuncios) {
        return jdbc.sql(SELECT + "WHERE anuncio_id IN (:ids) ORDER BY criada_em DESC, id DESC")
                .param("ids", anuncios).query(PropostaRepository::ler).list().stream()
                .collect(Collectors.groupingBy(Proposta::anuncioId));
    }

    @Override
    public Map<UUID, Integer> totais(Collection<UUID> anuncios) {
        return Colunas.totaisPorAnuncio(jdbc, "proposta", anuncios);
    }

    @Override
    public List<Proposta> doComprador(UUID compradorId, Pagina pagina) {
        String depois = pagina.depoisDe() == null ? "" : "AND (criada_em, id) < (:instanteDoCursor, :idDoCursor) ";
        return Colunas.comCursor(jdbc.sql(SELECT + "WHERE comprador_id = :comprador " + depois
                + "ORDER BY criada_em DESC, id DESC LIMIT :limite")
                .param("comprador", compradorId).param("limite", pagina.limite()), pagina)
                .query(PropostaRepository::ler).list();
    }

    @Override
    public int contarDoComprador(UUID compradorId) {
        return jdbc.sql("SELECT count(*) FROM proposta WHERE comprador_id = :comprador")
                .param("comprador", compradorId).query(Integer.class).single();
    }

    private static Proposta ler(ResultSet linha, int numero) throws SQLException {
        return new Proposta(Colunas.uuid(linha, "id"), Colunas.uuid(linha, "anuncio_id"),
                Colunas.uuid(linha, "comprador_id"), linha.getBigDecimal("valor"),
                linha.getBigDecimal("valor_contraproposta"), StatusProposta.valueOf(linha.getString("status")),
                Colunas.instante(linha, "criada_em"), Colunas.instante(linha, "expira_em"));
    }
}
