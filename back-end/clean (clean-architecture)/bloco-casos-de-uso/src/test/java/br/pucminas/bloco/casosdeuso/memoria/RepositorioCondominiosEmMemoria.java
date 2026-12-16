package br.pucminas.bloco.casosdeuso.memoria;

import br.pucminas.bloco.casosdeuso.portas.RepositorioCondominios;
import br.pucminas.bloco.entidades.Condominio;
import br.pucminas.bloco.entidades.CondominioId;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class RepositorioCondominiosEmMemoria implements RepositorioCondominios {

    private final Map<CondominioId, Condominio> condominios = new ConcurrentHashMap<>();

    @Override
    public Optional<Condominio> porId(CondominioId id) {
        return Optional.ofNullable(condominios.get(id));
    }

    @Override
    public List<CondominioId> todos() {
        return new ArrayList<>(condominios.keySet());
    }

    @Override
    public void salvar(Condominio condominio) {
        condominios.put(condominio.id(), condominio);
    }

    @Override
    public boolean bloquear(CondominioId id) {
        return condominios.containsKey(id);
    }
}
