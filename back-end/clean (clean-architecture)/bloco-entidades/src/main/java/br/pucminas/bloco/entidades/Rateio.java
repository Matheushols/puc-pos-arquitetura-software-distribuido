package br.pucminas.bloco.entidades;

import java.util.List;
import java.util.Objects;

/**
 * The apportionment of a month: an enterprise rule that holds for any condominium system. Once calculated it is
 * stored as it is and never recalculated (section 10.2).
 */
public final class Rateio implements Entidade {

    private final Competencia competencia;
    private final Dinheiro despesasOrdinarias;
    private final Dinheiro fundoReserva;
    private final Dinheiro sobraParaFundo;
    private final List<Cota> cotas;

    private Rateio(Competencia competencia, Dinheiro despesasOrdinarias, Dinheiro fundoReserva,
                   Dinheiro sobraParaFundo, List<Cota> cotas) {
        this.competencia = Objects.requireNonNull(competencia, "competencia");
        this.despesasOrdinarias = despesasOrdinarias;
        this.fundoReserva = fundoReserva;
        this.sobraParaFundo = sobraParaFundo;
        this.cotas = List.copyOf(cotas);
    }

    public static Rateio calcular(Competencia competencia, List<Despesa> despesas, List<Unidade> unidades,
                                  PoliticaFundo politica) {
        FracaoIdeal.exigirSomaUm(unidades.stream().map(Unidade::fracao).toList());          // RN01
        Dinheiro ordinarias = Dinheiro.somar(despesas.stream().map(Despesa::valor));
        Dinheiro fundo = politica.calcular(ordinarias);                                     // RN02
        Dinheiro total = ordinarias.mais(fundo);

        List<Cota> cotas = unidades.stream()
                .map(u -> new Cota(u.id(), u.fracao().aplicarA(total).arredondadoParaCima())) // RN03
                .toList();

        Dinheiro sobra = Dinheiro.somar(cotas.stream().map(Cota::valor)).menos(total);      // RN04
        return new Rateio(competencia, ordinarias, fundo, sobra, cotas);
    }

    /** A stored apportionment, read back exactly as it was closed. */
    public static Rateio reconstituir(Competencia competencia, Dinheiro despesasOrdinarias, Dinheiro fundoReserva,
                                      Dinheiro sobraParaFundo, List<Cota> cotas) {
        return new Rateio(competencia, despesasOrdinarias, fundoReserva, sobraParaFundo, cotas);
    }

    /** Ordinary expenses plus the reserve fund: what the quotas must cover. */
    public Dinheiro total() {
        return despesasOrdinarias.mais(fundoReserva);
    }

    public Competencia competencia() {
        return competencia;
    }

    public Dinheiro despesasOrdinarias() {
        return despesasOrdinarias;
    }

    public Dinheiro fundoReserva() {
        return fundoReserva;
    }

    public Dinheiro sobraParaFundo() {
        return sobraParaFundo;
    }

    public List<Cota> cotas() {
        return cotas;
    }
}
