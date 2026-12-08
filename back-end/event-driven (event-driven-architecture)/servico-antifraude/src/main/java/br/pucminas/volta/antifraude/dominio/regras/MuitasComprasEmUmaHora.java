package br.pucminas.volta.antifraude.dominio.regras;

import br.pucminas.volta.antifraude.dominio.CompraEmAvaliacao;
import br.pucminas.volta.antifraude.dominio.Historico;

import java.util.Optional;

/** RN08, rule 1: more than 5 purchases of the same user in the last 60 minutes (sliding window). */
public class MuitasComprasEmUmaHora implements RegraFraude {

    public static final String NOME = "MAIS_DE_5_COMPRAS_EM_60_MIN";
    private static final int MAXIMO_NA_JANELA = 5;

    @Override
    public Optional<String> avaliar(CompraEmAvaliacao compra, Historico historico) {
        return historico.comprasNaJanela() > MAXIMO_NA_JANELA ? Optional.of(NOME) : Optional.empty();
    }
}
