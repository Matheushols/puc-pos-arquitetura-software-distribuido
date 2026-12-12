package br.pucminas.trilha.plataforma.consumo;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * For services without a database (Busca, Notificacoes): remembers the latest events in memory. Their effects are
 * idempotent by nature (an index upsert) or tolerate a rare repeat (an e-mail), so a restart that forgets is fine.
 */
public class RegistroEmMemoria implements RegistroDeProcessados {

    private static final int CAPACIDADE = 50_000;

    private final Set<String> processados = Collections.newSetFromMap(Collections.synchronizedMap(
            new LinkedHashMap<>(1024, 0.75f, false) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Boolean> maisAntigo) {
                    return size() > CAPACIDADE;
                }
            }));

    @Override
    public boolean executarUmaVez(String consumidor, UUID eventoId, Runnable efeito) {
        String chave = consumidor + ":" + eventoId;
        if (!processados.add(chave)) {
            return false;
        }
        try {
            efeito.run();
            return true;
        } catch (RuntimeException e) {
            processados.remove(chave);
            throw e;
        }
    }
}
