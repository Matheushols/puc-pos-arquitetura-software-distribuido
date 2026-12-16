package br.pucminas.bloco.casosdeuso.memoria;

import br.pucminas.bloco.casosdeuso.portas.RepositorioCobrancas;
import br.pucminas.bloco.casosdeuso.portas.RepositorioUnidades;
import br.pucminas.bloco.entidades.Cobranca;
import br.pucminas.bloco.entidades.CobrancaId;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.ItemAdicional;
import br.pucminas.bloco.entidades.ReservaId;
import br.pucminas.bloco.entidades.UnidadeId;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class RepositorioCobrancasEmMemoria implements RepositorioCobrancas {

    private record Pendente(UnidadeId unidade, ItemAdicional item) {
    }

    private final RepositorioUnidades unidades;
    private final Map<CobrancaId, Cobranca> cobrancas = new LinkedHashMap<>();
    private final List<Pendente> pendentes = new ArrayList<>();

    public RepositorioCobrancasEmMemoria(RepositorioUnidades unidades) {
        this.unidades = unidades;
    }

    @Override
    public synchronized void salvar(Cobranca cobranca) {
        if (!cobrancas.containsKey(cobranca.id())) {
            pendentes.removeIf(p -> cobranca.adicionais().contains(p.item()));
        }
        cobrancas.put(cobranca.id(), cobranca);
    }

    @Override
    public synchronized Optional<Cobranca> porNossoNumeroParaAtualizar(String nossoNumero) {
        return cobrancas.values().stream().filter(c -> Objects.equals(c.nossoNumero(), nossoNumero)).findFirst();
    }

    @Override
    public synchronized List<Cobranca> daUnidade(UnidadeId unidade) {
        return cobrancas.values().stream().filter(c -> c.unidade().equals(unidade))
                .sorted(Comparator.comparing(Cobranca::competencia).reversed()).toList();
    }

    @Override
    public synchronized List<Cobranca> daCompetencia(CondominioId condominio, Competencia competencia) {
        return cobrancas.values().stream()
                .filter(c -> c.competencia().equals(competencia) && doCondominio(c, condominio)).toList();
    }

    @Override
    public synchronized List<Cobranca> emAberto(CondominioId condominio) {
        return cobrancas.values().stream().filter(c -> !c.estaPaga() && doCondominio(c, condominio)).toList();
    }

    @Override
    public synchronized List<ItemAdicional> itensPendentes(UnidadeId unidade) {
        return pendentes.stream().filter(p -> p.unidade().equals(unidade)).map(Pendente::item).toList();
    }

    @Override
    public synchronized void adicionarItemPendente(UnidadeId unidade, ItemAdicional item) {
        pendentes.add(new Pendente(unidade, item));
    }

    @Override
    public synchronized boolean removerItemPendenteDaReserva(ReservaId reserva) {
        return pendentes.removeIf(p -> reserva.equals(p.item().reserva()) && p.item().valor().ehPositivo());
    }

    public synchronized Cobranca daUnidadeNaCompetencia(UnidadeId unidade, Competencia competencia) {
        return cobrancas.values().stream()
                .filter(c -> c.unidade().equals(unidade) && c.competencia().equals(competencia))
                .findFirst().orElseThrow();
    }

    private boolean doCondominio(Cobranca cobranca, CondominioId condominio) {
        return unidades.porId(cobranca.unidade()).map(u -> u.condominio().equals(condominio)).orElse(false);
    }
}
