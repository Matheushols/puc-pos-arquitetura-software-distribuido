package br.pucminas.bloco.casosdeuso.memoria;

import br.pucminas.bloco.casosdeuso.portas.RepositorioUnidades;
import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.Unidade;
import br.pucminas.bloco.entidades.UnidadeId;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class RepositorioUnidadesEmMemoria implements RepositorioUnidades {

    private final Map<UnidadeId, Unidade> unidades = new LinkedHashMap<>();

    public RepositorioUnidadesEmMemoria(List<Unidade> iniciais) {
        salvarTodas(iniciais);
    }

    public RepositorioUnidadesEmMemoria() {
    }

    @Override
    public synchronized List<Unidade> doCondominio(CondominioId condominio) {
        return unidades.values().stream().filter(u -> u.condominio().equals(condominio))
                .sorted(Comparator.comparingInt((Unidade u) -> u.identificacao().length())
                        .thenComparing(Unidade::identificacao))
                .toList();
    }

    @Override
    public synchronized Optional<Unidade> porId(UnidadeId id) {
        return Optional.ofNullable(unidades.get(id));
    }

    @Override
    public synchronized void salvarTodas(List<Unidade> novas) {
        novas.forEach(u -> unidades.put(u.id(), u));
    }

    public Unidade porIdentificacao(String identificacao) {
        return unidades.values().stream().filter(u -> u.identificacao().equals(identificacao)).findFirst()
                .orElseThrow();
    }
}
