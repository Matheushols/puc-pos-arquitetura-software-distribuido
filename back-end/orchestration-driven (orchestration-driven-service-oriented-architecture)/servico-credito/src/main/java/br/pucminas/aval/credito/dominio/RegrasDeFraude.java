package br.pucminas.aval.credito.dominio;

import br.pucminas.aval.api.credito.NivelRisco;
import br.pucminas.aval.api.credito.ResultadoFraude;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * A deliberately small anti-fraud check: enough to exercise the three paths of RN06. A real one would be a model fed by
 * device, location and behaviour data.
 */
public final class RegrasDeFraude {

    /** Requests of the same CPF in the last 24 hours, this one excluded, that make it high risk. */
    static final int PEDIDOS_RECENTES_ALTO_RISCO = 3;
    static final BigDecimal VALOR_DE_ATENCAO = new BigDecimal("40000.00");
    static final BigDecimal RENDA_DE_ATENCAO = new BigDecimal("50000.00");

    private RegrasDeFraude() {
    }

    public static ResultadoFraude avaliar(BigDecimal valor, BigDecimal renda, long pedidosRecentesDoCpf) {
        if (pedidosRecentesDoCpf >= PEDIDOS_RECENTES_ALTO_RISCO) {
            return new ResultadoFraude(NivelRisco.ALTO_RISCO,
                    List.of(pedidosRecentesDoCpf + " pedidos do mesmo CPF nas últimas 24 h"));
        }
        List<String> motivos = new ArrayList<>();
        if (valor.compareTo(VALOR_DE_ATENCAO) >= 0) {
            motivos.add("Valor a partir de R$ 40.000,00");
        }
        if (renda.compareTo(RENDA_DE_ATENCAO) > 0) {
            motivos.add("Renda declarada acima de R$ 50.000,00");
        }
        return new ResultadoFraude(motivos.isEmpty() ? NivelRisco.NORMAL : NivelRisco.ATENCAO, List.copyOf(motivos));
    }
}
