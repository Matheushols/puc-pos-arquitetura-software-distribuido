package br.coop.sol.rateio.interno;

import br.coop.sol.rateio.ListaDeRateio;

import java.util.stream.Collectors;

/** RF04: the layout of the distributor. A header, one line per unit and a trailer with the totals to check. */
public final class ArquivoDaDistribuidora {

    private ArquivoDaDistribuidora() {
    }

    public static String escrever(ListaDeRateio lista) {
        String unidades = lista.cotas().stream()
                .map(cota -> "UC;" + cota.numeroUc() + ";" + cota.percentual().toPlainString() + "\n")
                .collect(Collectors.joining());
        return "RATEIO;" + lista.distribuidora() + ";" + lista.usina() + ";" + lista.ciclo() + "\n"
                + unidades
                + "TOTAL;" + lista.cotas().size() + ";" + lista.somaPercentuais().toPlainString() + "\n";
    }
}
