package br.pucminas.bloco.casosdeuso.memoria;

import br.pucminas.bloco.casosdeuso.portas.RepositorioRateios;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.Rateio;

import java.time.Instant;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class RepositorioRateiosEmMemoria implements RepositorioRateios {

    private record Chave(CondominioId condominio, Competencia competencia) {
    }

    private final Map<Chave, Rateio> rateios = new ConcurrentHashMap<>();
    private final Set<Chave> cobrados = new HashSet<>();

    @Override
    public boolean existe(CondominioId condominio, Competencia competencia) {
        return rateios.containsKey(new Chave(condominio, competencia));
    }

    @Override
    public Optional<Rateio> buscar(CondominioId condominio, Competencia competencia) {
        return Optional.ofNullable(rateios.get(new Chave(condominio, competencia)));
    }

    @Override
    public void salvar(CondominioId condominio, Rateio rateio, Instant fechadoEm) {
        if (rateios.putIfAbsent(new Chave(condominio, rateio.competencia()), rateio) != null) {
            throw new IllegalStateException("competência já fechada");
        }
    }

    @Override
    public boolean cobrado(CondominioId condominio, Competencia competencia) {
        return cobrados.contains(new Chave(condominio, competencia));
    }

    @Override
    public void marcarCobrado(CondominioId condominio, Competencia competencia, Instant cobradoEm) {
        cobrados.add(new Chave(condominio, competencia));
    }
}
