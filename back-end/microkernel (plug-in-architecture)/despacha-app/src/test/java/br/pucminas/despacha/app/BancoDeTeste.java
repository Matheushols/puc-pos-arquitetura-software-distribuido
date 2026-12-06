package br.pucminas.despacha.app;

import org.springframework.jdbc.core.JdbcTemplate;

/** Wipes what the tests write, keeping the reference data (ZIP table and installed plugins). */
public final class BancoDeTeste {

    private BancoDeTeste() {
    }

    public static void limpar(JdbcTemplate jdbc) {
        for (String tabela : new String[]{"envio", "opcao_frete", "resultado_plugin", "cotacao", "plugin_ativo",
                "regra_frete_gratis", "loja"}) {
            jdbc.update("delete from " + tabela);
        }
    }
}
