package br.pucminas.balcao.monolito;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Map;

/** The physical stock: section 8.3 keeps it here, and the new Estoque only reads it through CDC. */
@Component
class Estoque {

    private final JdbcTemplate jdbc;

    Estoque(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    void baixar(int loja, String ean, int unidades) {
        BigDecimal quantidade = emColuna(ean, unidades);
        int linhas = jdbc.update("""
                UPDATE estoque_loja SET qt_atual = qt_atual - ?
                 WHERE cd_loja = ? AND cd_ean = ? AND qt_atual >= ?""", quantidade, loja, ean, quantidade);
        exigirUmaLinha(linhas);
    }

    void reservarParaOSite(int loja, String ean, int unidades) {
        BigDecimal quantidade = emColuna(ean, unidades);
        int linhas = jdbc.update("""
                UPDATE estoque_loja SET qt_reservada_web = qt_reservada_web + ?
                 WHERE cd_loja = ? AND cd_ean = ? AND qt_atual - qt_reservada_web >= ?""",
                quantidade, loja, ean, quantidade);
        exigirUmaLinha(linhas);
    }

    void liberarReservaDoSite(int loja, String ean, int unidades) {
        jdbc.update("UPDATE estoque_loja SET qt_reservada_web = qt_reservada_web - ? WHERE cd_loja = ? AND cd_ean = ?",
                emColuna(ean, unidades), loja, ean);
    }

    private BigDecimal emColuna(String ean, int unidades) {
        Map<String, Object> produto = jdbc.queryForList(
                        "SELECT fl_fracionado, qt_por_caixa FROM produto WHERE cd_ean = ?", ean).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Produto não cadastrado."));
        return RegrasAntigas.quantidade(unidades, (String) produto.get("fl_fracionado"),
                (Integer) produto.get("qt_por_caixa"));
    }

    private static void exigirUmaLinha(int linhas) {
        if (linhas == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Sem estoque na loja.");
        }
    }
}
