package br.pucminas.garagem.plataforma;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import br.pucminas.garagem.plataforma.cifra.Cifrador;
import br.pucminas.garagem.plataforma.erros.ErroDeOperacao;
import br.pucminas.garagem.plataforma.escalares.Escalares;
import br.pucminas.garagem.plataforma.identidade.CabecalhosInternos;
import br.pucminas.garagem.plataforma.identidade.Identidade;
import br.pucminas.garagem.plataforma.paginacao.Conexao;
import br.pucminas.garagem.plataforma.paginacao.Cursor;
import br.pucminas.garagem.plataforma.paginacao.Id;
import br.pucminas.garagem.plataforma.paginacao.Pagina;
import graphql.GraphQLContext;
import graphql.schema.CoercingParseValueException;

class PlataformaTest {

    private static final GraphQLContext CONTEXTO = GraphQLContext.getDefault();

    @Test
    void idPublicoVaiEVolta() {
        UUID uuid = UUID.randomUUID();
        assertThat(Id.ANUNCIO.ler(Id.ANUNCIO.publicar(uuid))).contains(uuid);
        assertThat(Id.ANUNCIO.publicar(new UUID(0, 0x1a80a6))).isEqualTo("an_7Hq2");
        assertThat(Id.ANUNCIO.ler(Id.ANUNCIO.publicar(new UUID(-1, -1)))).contains(new UUID(-1, -1));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "an_", "ve_7Hq2", "an_7H-2", "an_zzzzzzzzzzzzzzzzzzzzzz", "an_zzzzzzzzzzzzzzzzzzzzzzzzz"})
    void idDeOutroTipoOuMalFormadoNaoExiste(String texto) {
        assertThat(Id.ANUNCIO.ler(texto)).isEmpty();
    }

    @Test
    void cursorGuardaMicrossegundos() {
        Cursor cursor = new Cursor(Instant.parse("2027-03-06T13:15:01.123456Z"), UUID.randomUUID());
        assertThat(Cursor.decodificar(cursor.codificar())).isEqualTo(cursor);
        assertThat(Cursor.decodificar(null)).isNull();
        assertThatThrownBy(() -> Cursor.decodificar("lixo")).isInstanceOf(ErroDeOperacao.class);
    }

    @Test
    void conexaoSabeSeHaProximaPagina() {
        Pagina pagina = Pagina.de(2, null);
        var conexao = Conexao.montar(List.of(1, 2, 3), pagina, n -> new Cursor(Instant.EPOCH, new UUID(0, n)), null);
        assertThat(conexao.edges()).extracting(Conexao.Aresta::node).containsExactly(1, 2);
        assertThat(conexao.pageInfo().hasNextPage()).isTrue();
        assertThat(conexao.pageInfo().endCursor()).isEqualTo(conexao.edges().getLast().cursor());
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 101})
    void primeirosForaDaFaixa(int first) {
        assertThatThrownBy(() -> Pagina.de(first, null)).isInstanceOf(ErroDeOperacao.class);
    }

    @Test
    void dinheiroViajaComoTextoComDuasCasas() {
        var dinheiro = Escalares.DINHEIRO.getCoercing();
        assertThat(dinheiro.serialize(new BigDecimal("68900"), CONTEXTO, Locale.ROOT)).isEqualTo("68900.00");
        assertThat(dinheiro.parseValue("70000.5", CONTEXTO, Locale.ROOT)).isEqualTo(new BigDecimal("70000.50"));
        for (Object invalido : new Object[] {70000.0, 70000, "-1", "1e5", "1.234", "70.000,00"}) {
            assertThatThrownBy(() -> dinheiro.parseValue(invalido, CONTEXTO, Locale.ROOT))
                    .isInstanceOf(CoercingParseValueException.class);
        }
    }

    @Test
    void semUsuarioNoCabecalhoEVisitante() {
        assertThat(CabecalhosInternos.ler(nome -> null)).isEqualTo(Identidade.VISITANTE);
        UUID usuario = UUID.randomUUID();
        Identidade lida = CabecalhosInternos.ler(Map.of(CabecalhosInternos.USUARIO, usuario.toString(),
                CabecalhosInternos.PAPEIS, "comprador,lojista")::get);
        assertThat(lida.usuarioId()).isEqualTo(usuario);
        assertThat(lida.temPapel(Identidade.LOJISTA)).isTrue();
        assertThatThrownBy(lida::exigirVendedor).hasMessageContaining("vendedores");
    }

    @Test
    void cifraNaoRepeteOMesmoTexto() {
        Cifrador cifrador = new Cifrador("Z2FyYWdlbS1leGVtcGxvLXRlbGVmb25lLTMyLWJ5dGU=");
        String cifrado = cifrador.cifrar("31 99999-0000");
        assertThat(cifrado).isNotEqualTo(cifrador.cifrar("31 99999-0000"));
        assertThat(cifrador.decifrar(cifrado)).isEqualTo("31 99999-0000");
    }
}
