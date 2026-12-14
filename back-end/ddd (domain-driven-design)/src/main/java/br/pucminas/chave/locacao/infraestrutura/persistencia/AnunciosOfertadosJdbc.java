package br.pucminas.chave.locacao.infraestrutura.persistencia;

import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.PessoaId;
import br.pucminas.chave.locacao.dominio.anuncio.AnuncioOfertado;
import br.pucminas.chave.locacao.dominio.anuncio.AnunciosOfertados;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
class AnunciosOfertadosJdbc implements AnunciosOfertados {

    private final JdbcClient jdbc;

    AnunciosOfertadosJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<AnuncioOfertado> porId(AnuncioId anuncioId) {
        return jdbc.sql("""
                        SELECT anuncio_id, proprietario_id, valor_pedido, disponivel
                          FROM locacao.anuncio_ofertado WHERE anuncio_id = ?""")
                .param(anuncioId.valor())
                .query((rs, linha) -> new AnuncioOfertado(new AnuncioId(rs.getObject("anuncio_id", UUID.class)),
                        new PessoaId(rs.getObject("proprietario_id", UUID.class)),
                        Dinheiro.de(rs.getBigDecimal("valor_pedido")), rs.getBoolean("disponivel")))
                .optional();
    }

    @Override
    public void gravar(AnuncioOfertado anuncio) {
        jdbc.sql("""
                        INSERT INTO locacao.anuncio_ofertado (anuncio_id, proprietario_id, valor_pedido, disponivel)
                        VALUES (?, ?, ?, ?)
                        ON CONFLICT (anuncio_id) DO UPDATE
                           SET valor_pedido = EXCLUDED.valor_pedido, disponivel = EXCLUDED.disponivel""")
                .params(anuncio.anuncioId().valor(), anuncio.proprietario().valor(), anuncio.valorPedido().valor(),
                        anuncio.disponivel())
                .update();
    }

    @Override
    public void marcarIndisponivel(AnuncioId anuncioId) {
        jdbc.sql("UPDATE locacao.anuncio_ofertado SET disponivel = false WHERE anuncio_id = ?")
                .param(anuncioId.valor()).update();
    }
}
