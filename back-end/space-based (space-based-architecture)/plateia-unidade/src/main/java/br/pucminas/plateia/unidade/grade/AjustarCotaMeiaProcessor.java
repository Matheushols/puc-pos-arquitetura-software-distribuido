package br.pucminas.plateia.unidade.grade;

import br.pucminas.plateia.modelo.CotaShow;
import com.hazelcast.map.EntryProcessor;

import java.util.Map;

/** RN10: one operation at a time on the show key, so the count never passes the legal quota (15.7). */
public record AjustarCotaMeiaProcessor(int quantidade) implements EntryProcessor<String, CotaShow, Boolean> {

    @Override
    public Boolean process(Map.Entry<String, CotaShow> entrada) {
        CotaShow cota = entrada.getValue();
        if (cota == null || (quantidade > 0 && !cota.cabe(quantidade))) {
            return false;
        }
        entrada.setValue(cota.somar(Math.max(quantidade, -cota.meiasUsadas())));
        return true;
    }
}
