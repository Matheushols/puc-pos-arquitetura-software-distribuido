package br.pucminas.martelo.persistencia;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.pucminas.martelo.aplicacao.portas.Arremates;
import br.pucminas.martelo.dominio.Arremate;

@Repository
class ArremateRepository implements Arremates {

    private final JdbcClient jdbc;

    ArremateRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void incluir(UUID loteId, Arremate arremate, Instant agora) {
        jdbc.sql("""
                INSERT INTO arremate (lote_id, comprador_id, valor_por_cabeca, total_lote, comissao, arrematado_em)
                VALUES (:lote, :comprador, :valor, :total, :comissao, :agora)
                """)
                .param("lote", loteId).param("comprador", arremate.compradorId())
                .param("valor", arremate.valorPorCabeca()).param("total", arremate.totalLote())
                .param("comissao", arremate.comissao()).param("agora", Colunas.noBanco(agora)).update();
    }

    @Override
    public Map<UUID, Arremate> doLeilao(UUID leilaoId) {
        Map<UUID, Arremate> porLote = new HashMap<>();
        jdbc.sql("""
                SELECT a.lote_id, a.comprador_id, a.valor_por_cabeca, a.total_lote, a.comissao
                FROM arremate a JOIN lote l ON l.id = a.lote_id WHERE l.leilao_id = :leilao
                """).param("leilao", leilaoId).query(linha -> {
                    porLote.put(Colunas.uuid(linha, "lote_id"), new Arremate(Colunas.uuid(linha, "comprador_id"),
                            linha.getBigDecimal("valor_por_cabeca"), linha.getBigDecimal("total_lote"),
                            linha.getBigDecimal("comissao")));
                });
        return porLote;
    }
}
