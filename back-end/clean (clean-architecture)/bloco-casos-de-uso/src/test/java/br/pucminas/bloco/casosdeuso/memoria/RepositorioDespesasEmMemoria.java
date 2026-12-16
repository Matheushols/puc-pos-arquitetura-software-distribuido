package br.pucminas.bloco.casosdeuso.memoria;

import br.pucminas.bloco.casosdeuso.portas.RepositorioDespesas;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.Despesa;

import java.util.ArrayList;
import java.util.List;

public class RepositorioDespesasEmMemoria implements RepositorioDespesas {

    private final List<Despesa> despesas = new ArrayList<>();

    public RepositorioDespesasEmMemoria(List<Despesa> iniciais) {
        despesas.addAll(iniciais);
    }

    public RepositorioDespesasEmMemoria() {
    }

    @Override
    public synchronized List<Despesa> daCompetencia(CondominioId condominio, Competencia competencia) {
        return despesas.stream()
                .filter(d -> d.condominio().equals(condominio) && d.competencia().equals(competencia)).toList();
    }

    @Override
    public synchronized void salvar(Despesa despesa) {
        despesas.add(despesa);
    }
}
