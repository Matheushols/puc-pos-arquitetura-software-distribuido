package br.pucminas.bloco.adaptadores.entrada.cli;

import br.pucminas.bloco.casosdeuso.cobranca.LinhaInadimplente;
import br.pucminas.bloco.casosdeuso.cobranca.RespostaInadimplencia;
import br.pucminas.bloco.casosdeuso.cobranca.SaidaInadimplencia;

import java.io.PrintWriter;

import static br.pucminas.bloco.adaptadores.entrada.FormatoBrasileiro.data;
import static br.pucminas.bloco.adaptadores.entrada.FormatoBrasileiro.moeda;
import static br.pucminas.bloco.adaptadores.entrada.FormatoBrasileiro.numero;

/** RF06 as a table for people or as CSV for spreadsheets ({@code --formato csv}). */
public class ApresentadorInadimplenciaTexto extends ApresentadorTexto implements SaidaInadimplencia {

    public enum Formato { TABELA, CSV }

    private final Formato formato;

    public ApresentadorInadimplenciaTexto(PrintWriter saida, PrintWriter erros, Formato formato) {
        super(saida, erros);
        this.formato = formato;
    }

    @Override
    public void apresentar(RespostaInadimplencia r) {
        if (formato == Formato.CSV) {
            csv(r);
        } else {
            tabela(r);
        }
        sucesso();
    }

    private void tabela(RespostaInadimplencia r) {
        saida.println(r.nomeDoCondominio() + " — inadimplentes em " + data(r.data()));
        saida.println();
        if (r.unidades().isEmpty()) {
            saida.println("  Nenhuma unidade com cota vencida.");
            return;
        }
        saida.println("  Unidade   Vencidas  Desde     Original       Encargos       Total devido");
        for (LinhaInadimplente u : r.unidades()) {
            saida.printf("  %-8s  %8d  %-8s  R$ %10s  R$ %10s  R$ %10s%n", u.unidade(), u.cobrancasVencidas(),
                    u.maisAntiga().rotulo(), numero(u.valorOriginal()), numero(u.encargos()),
                    numero(u.totalDevido()));
        }
        saida.println();
        saida.println("  Total devido: " + moeda(r.totalDevido()));
    }

    private void csv(RespostaInadimplencia r) {
        saida.println("unidade;cobrancas_vencidas;desde;valor_original;encargos;total_devido");
        for (LinhaInadimplente u : r.unidades()) {
            saida.println(String.join(";", u.unidade(), String.valueOf(u.cobrancasVencidas()),
                    u.maisAntiga().toString(), u.valorOriginal().toString(), u.encargos().toString(),
                    u.totalDevido().toString()));
        }
    }
}
