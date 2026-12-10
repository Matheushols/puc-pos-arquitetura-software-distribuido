package br.pucminas.plateia.unidade.grade;

import br.pucminas.plateia.modelo.Lugar;
import com.hazelcast.map.EntryProcessor;

import java.util.Map;

/** Runs on the partition that owns the seat. There are never two runs at the same time for the same key (9.2). */
public record ReservarLugarProcessor(String reservaId, String setorId)
        implements EntryProcessor<String, Lugar, ResultadoLugar> {

    @Override
    public ResultadoLugar process(Map.Entry<String, Lugar> entrada) {
        Lugar lugar = entrada.getValue();
        if (lugar == null || !lugar.setorId().equals(setorId)) {
            return ResultadoLugar.recusado(null);
        }
        if (!lugar.disponivel()) {
            return ResultadoLugar.recusado(lugar);
        }
        Lugar reservado = lugar.reservar(reservaId);
        entrada.setValue(reservado);
        return ResultadoLugar.ok(reservado);
    }
}
