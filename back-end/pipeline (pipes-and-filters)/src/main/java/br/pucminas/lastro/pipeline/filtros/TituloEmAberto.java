package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.dominio.TipoTitulo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * An open bill in the snapshot the reconciler receives when the import starts.
 *
 * @param versao         optimistic-lock version at snapshot time (RN20)
 * @param nomesNoExtrato the contact's aliases, already normalized
 */
public record TituloEmAberto(long id, long versao, TipoTitulo tipo, BigDecimal valor, LocalDate vencimento,
                             String categoria, List<String> nomesNoExtrato) {

    public TituloEmAberto {
        nomesNoExtrato = List.copyOf(nomesNoExtrato);
    }
}
