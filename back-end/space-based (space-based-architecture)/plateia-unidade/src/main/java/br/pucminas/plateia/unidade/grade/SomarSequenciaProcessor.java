package br.pucminas.plateia.unidade.grade;

import com.hazelcast.map.EntryProcessor;

import java.util.Map;

/**
 * Adds to a sequence and returns the new value, on the partition that owns it. The open source Hazelcast 5.5 has no
 * CP subsystem, so the sequences of section 9.1 are map entries changed one operation at a time, with a backup.
 * With esperado set, it only changes when the current value is the expected one (compare and set).
 */
public record SomarSequenciaProcessor(long quantidade, Long esperado) implements EntryProcessor<String, Long, Long> {

    @Override
    public Long process(Map.Entry<String, Long> entrada) {
        long atual = entrada.getValue() == null ? 0 : entrada.getValue();
        if (esperado != null && esperado != atual) {
            return atual;
        }
        long novo = atual + quantidade;
        entrada.setValue(novo);
        return novo;
    }
}
