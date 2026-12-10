package br.pucminas.plateia.unidade.grade;

import br.pucminas.plateia.modelo.Lugar;
import com.hazelcast.map.EntryProcessor;

import java.util.Map;

/** The inverse of ReservarLugarProcessor: only releases a seat still held by this reservation. */
public record LiberarLugarProcessor(String reservaId) implements EntryProcessor<String, Lugar, ResultadoLugar> {

    @Override
    public ResultadoLugar process(Map.Entry<String, Lugar> entrada) {
        Lugar lugar = entrada.getValue();
        if (lugar == null || !lugar.reservadoPor(reservaId)) {
            return ResultadoLugar.recusado(lugar);
        }
        Lugar liberado = lugar.liberar();
        entrada.setValue(liberado);
        return ResultadoLugar.ok(liberado);
    }
}
