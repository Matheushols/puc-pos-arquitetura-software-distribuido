package br.pucminas.plateia.unidade.grade;

import com.hazelcast.map.IMap;

/** A gapless sequence kept in the grid: queue positions and the admission line. */
public final class Sequencia {

    private final IMap<String, Long> mapa;
    private final String chave;

    Sequencia(IMap<String, Long> mapa, String chave) {
        this.mapa = mapa;
        this.chave = chave;
    }

    public long get() {
        Long valor = mapa.get(chave);
        return valor == null ? 0 : valor;
    }

    public long incrementAndGet() {
        return mapa.executeOnKey(chave, new SomarSequenciaProcessor(1, null));
    }

    /** Reserves a block of positions: returns the value before the addition. */
    public long getAndAdd(long quantidade) {
        return mapa.executeOnKey(chave, new SomarSequenciaProcessor(quantidade, null)) - quantidade;
    }

    public boolean compareAndSet(long esperado, long novo) {
        return mapa.executeOnKey(chave, new SomarSequenciaProcessor(novo - esperado, esperado)) == novo;
    }
}
