package br.pucminas.garagem.precos.fipe;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Reference values in batch: first the cache, then only what is missing from the external table. */
@Service
public class TabelaFipe {

    private static final Logger LOG = LoggerFactory.getLogger(TabelaFipe.class);

    private final CacheFipe cache;
    private final ClienteFipe cliente;

    TabelaFipe(CacheFipe cache, ClienteFipe cliente) {
        this.cache = cache;
        this.cliente = cliente;
    }

    public Map<ModeloFipe, ConsultaFipe> consultar(Collection<ModeloFipe> modelos) {
        List<ModeloFipe> pedidos = List.copyOf(modelos);
        Map<ModeloFipe, ValorFipe> guardados = cache.buscar(pedidos);
        List<ModeloFipe> faltantes = pedidos.stream().filter(modelo -> !guardados.containsKey(modelo)).toList();
        Map<ModeloFipe, ConsultaFipe> respostas = new HashMap<>(cliente.valores(faltantes));
        cache.guardar(novos(respostas));
        guardados.forEach((modelo, valor) ->
                respostas.put(modelo, new ConsultaFipe.Respondida(Optional.of(valor))));
        LOG.info("FIPE: {} modelos, {} no cache, {} chamadas à tabela", pedidos.size(), guardados.size(),
                faltantes.size());
        return respostas;
    }

    private static Map<ModeloFipe, ValorFipe> novos(Map<ModeloFipe, ConsultaFipe> respostas) {
        Map<ModeloFipe, ValorFipe> novos = new HashMap<>();
        respostas.forEach((modelo, resposta) -> {
            if (resposta instanceof ConsultaFipe.Respondida respondida) {
                respondida.valor().ifPresent(valor -> novos.put(modelo, valor));
            }
        });
        return novos;
    }
}
