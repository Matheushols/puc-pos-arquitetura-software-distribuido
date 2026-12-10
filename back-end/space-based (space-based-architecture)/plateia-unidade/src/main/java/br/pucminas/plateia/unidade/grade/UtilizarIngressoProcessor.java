package br.pucminas.plateia.unidade.grade;

import br.pucminas.plateia.modelo.Ingresso;
import com.hazelcast.map.EntryProcessor;

import java.io.Serializable;
import java.time.Instant;
import java.util.Map;

/** RN13: only one entrance per ticket, even if two gates read the same QR code at once. */
public record UtilizarIngressoProcessor(Instant agora)
        implements EntryProcessor<String, Ingresso, UtilizarIngressoProcessor.Resultado> {

    public record Resultado(boolean liberado, Ingresso ingresso) implements Serializable {
    }

    @Override
    public Resultado process(Map.Entry<String, Ingresso> entrada) {
        Ingresso ingresso = entrada.getValue();
        if (ingresso == null || ingresso.utilizado()) {
            return new Resultado(false, ingresso);
        }
        Ingresso utilizado = ingresso.utilizar(agora);
        entrada.setValue(utilizado);
        return new Resultado(true, utilizado);
    }
}
