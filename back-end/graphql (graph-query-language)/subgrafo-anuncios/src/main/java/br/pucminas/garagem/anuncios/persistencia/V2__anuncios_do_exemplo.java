package br.pucminas.garagem.anuncios.persistencia;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.stereotype.Component;

import br.pucminas.garagem.plataforma.cifra.Cifrador;
import br.pucminas.garagem.plataforma.paginacao.Id;

/**
 * The fictitious ads of section 18. It is a Java migration because the plates are encrypted with the key of the
 * environment. The events go through the outbox, like any other ad, so the other subgraph learns about them.
 */
@Component
class V2__anuncios_do_exemplo extends BaseJavaMigration {

    private static final int FOTOS_POR_ANUNCIO = 12;
    /** Same prefix as the seller ids of the Vendedores subgraph. */
    private static final String PREFIXO_DO_VENDEDOR = "00000000-0000-4000-8000-000000000";

    private final Cifrador cifrador;

    V2__anuncios_do_exemplo(Cifrador cifrador) {
        this.cifrador = cifrador;
    }

    @Override
    public void migrate(Context contexto) throws Exception {
        Instant maisRecente = Instant.now().truncatedTo(ChronoUnit.HOURS);
        List<String[]> linhas = ler();
        for (int posicao = 0; posicao < linhas.size(); posicao++) {
            inserir(contexto.getConnection(), linhas.get(posicao), maisRecente.minus(posicao, ChronoUnit.HOURS));
        }
    }

    private static List<String[]> ler() throws IOException {
        try (BufferedReader leitor = new BufferedReader(new InputStreamReader(
                V2__anuncios_do_exemplo.class.getResourceAsStream("/exemplo/anuncios.csv"), StandardCharsets.UTF_8))) {
            return leitor.lines().filter(linha -> !linha.isBlank() && !linha.startsWith("#"))
                    .map(linha -> linha.split(";")).toList();
        }
    }

    private void inserir(Connection conexao, String[] c, Instant publicadoEm) throws SQLException {
        UUID id = Id.ANUNCIO.ler(c[0]).orElseThrow();
        UUID vendedor = UUID.fromString(PREFIXO_DO_VENDEDOR + c[1]);
        OffsetDateTime quando = publicadoEm.atOffset(ZoneOffset.UTC);
        executar(conexao, """
                INSERT INTO anuncio (id, vendedor_id, codigo_fipe, titulo, marca, modelo, preco, ano, quilometragem,
                                     cambio, cidade, opcionais, placa_cifrada, final_placa, status, publicado_em)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, '{ar-condicionado,direção elétrica,central multimídia}',
                        ?, ?, ?, ?)
                """, id, vendedor, c[2], c[3], c[4], c[5], new BigDecimal(c[6]), Integer.valueOf(c[7]),
                Integer.valueOf(c[8]), c[9], c[10], cifrador.cifrar(c[11]),
                Character.digit(c[11].charAt(c[11].length() - 1), 10), c[12], quando);
        executar(conexao, """
                INSERT INTO foto (id, anuncio_id, ordem, url)
                SELECT gen_random_uuid(), ?, n, 'https://img.garagem.exemplo/' || ? || '/' || n || '.jpg'
                FROM generate_series(1, ?) AS n
                """, id, c[0], FOTOS_POR_ANUNCIO);
        executar(conexao, """
                INSERT INTO outbox (anuncio_id, tipo, dados, criado_em)
                VALUES (?, 'ANUNCIO_PUBLICADO',
                        jsonb_build_object('vendedorId', ?::text, 'preco', ?::text, 'status', ?::text), ?)
                """, id, vendedor.toString(), c[6], c[12], quando);
    }

    private static void executar(Connection conexao, String sql, Object... valores) throws SQLException {
        try (PreparedStatement comando = conexao.prepareStatement(sql)) {
            for (int i = 0; i < valores.length; i++) {
                comando.setObject(i + 1, valores[i]);
            }
            comando.executeUpdate();
        }
    }
}
