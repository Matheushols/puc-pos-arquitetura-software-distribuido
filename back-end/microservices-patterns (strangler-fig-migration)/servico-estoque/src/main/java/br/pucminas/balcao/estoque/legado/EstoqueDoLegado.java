package br.pucminas.balcao.estoque.legado;

import br.pucminas.balcao.estoque.comandos.Reservas;
import br.pucminas.balcao.estoque.comandos.SaldoLoja;
import br.pucminas.balcao.estoque.comandos.Saldos;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/** Applies to the balances what the tills and the back office changed in the old database. */
@Service
class EstoqueDoLegado {

    private final Saldos saldos;
    private final Reservas reservas;
    private final JdbcTemplate jdbc;

    EstoqueDoLegado(Saldos saldos, Reservas reservas, JdbcTemplate jdbc) {
        this.saldos = saldos;
        this.reservas = reservas;
        this.jdbc = jdbc;
    }

    @Transactional
    public void movimento(MudancaDoLegado mudanca) {
        TradutorDoEstoque.Movimento novo = TradutorDoEstoque.movimento(mudanca.linha());
        BigDecimal atual = mudanca.apagada() ? BigDecimal.ZERO : novo.quantidade();
        SaldoLoja antes = saldos.criarETravar(novo.sku(), novo.lojaId());
        if (antes.jaViu(mudanca.posicao())) {
            return;
        }
        saldos.guardarQuantidadesDoLegado(novo.sku(), novo.lojaId(), atual, novo.reservadaWeb());
        aplicar(antes, atual, novo.reservadaWeb(), unidadesPorCaixa(novo.sku()), mudanca.posicao());
    }

    @Transactional
    public void produto(MudancaDoLegado mudanca) {
        if (mudanca.apagada()) {
            return;
        }
        String sku = mudanca.linha().required("cd_ean").asText();
        int unidadesPorCaixa = TradutorDoEstoque.unidadesPorCaixa(mudanca.linha());
        int alteradas = jdbc.update("""
                INSERT INTO fracionamento (sku, unidades_por_caixa, versao_cdc) VALUES (?, ?, ?)
                ON CONFLICT (sku) DO UPDATE SET unidades_por_caixa = excluded.unidades_por_caixa,
                                                versao_cdc = excluded.versao_cdc
                 WHERE fracionamento.versao_cdc < excluded.versao_cdc""", sku, unidadesPorCaixa, mudanca.posicao());
        if (alteradas == 0) {
            return;
        }
        for (SaldoLoja saldo : saldos.travarTodos(sku)) {
            BigDecimal[] quantidades = saldos.quantidadesDoLegado(sku, saldo.lojaId());
            aplicar(saldo, quantidades[0], quantidades[1], unidadesPorCaixa, saldo.versaoCdc());
        }
    }

    /** A stock row may come before its product; until then nothing is offered, because the unit is unknown. */
    private int unidadesPorCaixa(String sku) {
        List<Integer> conhecida = jdbc.queryForList(
                "SELECT unidades_por_caixa FROM fracionamento WHERE sku = ? FOR SHARE", Integer.class, sku);
        return conhecida.isEmpty() ? 0 : conhecida.getFirst();
    }

    private void aplicar(SaldoLoja antes, BigDecimal atual, BigDecimal web, int unidadesPorCaixa, long posicao) {
        SaldoLoja depois = antes.comEstoqueDoLegado(TradutorDoEstoque.unidades(atual, unidadesPorCaixa),
                TradutorDoEstoque.unidades(web, unidadesPorCaixa), posicao);
        if (depois.equals(antes)) {
            return;
        }
        saldos.salvar(depois);
        reservas.avisarRisco(antes, depois);
    }
}
