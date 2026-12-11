package br.pucminas.aval.credito.persistencia;

import br.pucminas.aval.api.credito.DecisaoPolitica;
import br.pucminas.aval.api.credito.ResultadoBiro;
import br.pucminas.aval.api.credito.ResultadoPolitica;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Bureau queries and policy decisions: one row per request, whatever the number of retries. */
@Repository
public class RepositorioCredito {

    private static final String SEPARADOR = "\n";

    private final JdbcClient banco;

    public RepositorioCredito(JdbcClient banco) {
        this.banco = banco;
    }

    public void registrarConsulta(UUID pedidoId, String cpfHash, ResultadoBiro resultado, Instant agora) {
        banco.sql("""
                        INSERT INTO consulta_biro (id, pedido_id, cpf_hash, disponivel, score, restricao, consultada_em)
                        VALUES (:id, :pedido, :cpf, :disponivel, :score, :restricao, :agora)
                        ON CONFLICT (pedido_id) DO UPDATE SET disponivel = EXCLUDED.disponivel, score = EXCLUDED.score,
                            restricao = EXCLUDED.restricao, consultada_em = EXCLUDED.consultada_em""")
                .param("id", UUID.randomUUID())
                .param("pedido", pedidoId)
                .param("cpf", cpfHash)
                .param("disponivel", resultado.disponivel())
                .param("score", resultado.score())
                .param("restricao", resultado.restricao())
                .param("agora", Timestamp.from(agora))
                .update();
    }

    /** Other requests of the same CPF since the given instant, for the anti-fraud check. */
    public long pedidosDoCpfDesde(String cpfHash, UUID excetoPedido, Instant desde) {
        return banco.sql("""
                        SELECT count(*) FROM consulta_biro
                        WHERE cpf_hash = :cpf AND pedido_id <> :pedido AND consultada_em >= :desde""")
                .param("cpf", cpfHash)
                .param("pedido", excetoPedido)
                .param("desde", Timestamp.from(desde))
                .query(Long.class)
                .single();
    }

    /** Keeps the first decision of a request: a repeated activity gets the same answer. */
    public DecisaoPolitica registrarDecisao(UUID pedidoId, DecisaoPolitica decisao) {
        banco.sql("""
                        INSERT INTO decisao_credito (id, pedido_id, resultado, taxa_mensal, valor_maximo, motivos, versao_politica)
                        VALUES (:id, :pedido, :resultado, :taxa, :maximo, :motivos, :versao)
                        ON CONFLICT (pedido_id) DO NOTHING""")
                .param("id", UUID.randomUUID())
                .param("pedido", pedidoId)
                .param("resultado", decisao.resultado().name())
                .param("taxa", decisao.taxaMensal())
                .param("maximo", decisao.valorMaximo())
                .param("motivos", String.join(SEPARADOR, decisao.motivos()))
                .param("versao", decisao.versaoPolitica())
                .update();
        return decisaoDo(pedidoId).orElseThrow();
    }

    public Optional<DecisaoPolitica> decisaoDo(UUID pedidoId) {
        return banco.sql("""
                        SELECT resultado, taxa_mensal, valor_maximo, motivos, versao_politica
                        FROM decisao_credito WHERE pedido_id = :pedido""")
                .param("pedido", pedidoId)
                .query((linha, i) -> new DecisaoPolitica(
                        ResultadoPolitica.valueOf(linha.getString("resultado")),
                        linha.getBigDecimal("taxa_mensal"),
                        linha.getBigDecimal("valor_maximo"),
                        motivos(linha.getString("motivos")),
                        linha.getString("versao_politica")))
                .optional();
    }

    private static List<String> motivos(String texto) {
        return texto == null || texto.isEmpty() ? List.of() : Arrays.asList(texto.split(SEPARADOR));
    }
}
