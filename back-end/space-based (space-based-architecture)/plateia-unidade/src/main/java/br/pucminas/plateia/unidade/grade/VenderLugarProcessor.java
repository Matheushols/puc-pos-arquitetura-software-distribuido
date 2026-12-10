package br.pucminas.plateia.unidade.grade;

import br.pucminas.plateia.modelo.EstadoLugar;
import br.pucminas.plateia.modelo.Lugar;
import com.hazelcast.map.EntryProcessor;

import java.util.Map;

/** RESERVADO to VENDIDO for the paying reservation. Selling it again for the same reservation changes nothing. */
public record VenderLugarProcessor(String reservaId) implements EntryProcessor<String, Lugar, ResultadoLugar> {

    @Override
    public ResultadoLugar process(Map.Entry<String, Lugar> entrada) {
        Lugar lugar = entrada.getValue();
        if (lugar != null && lugar.estado() == EstadoLugar.VENDIDO && reservaId.equals(lugar.reservaId())) {
            return ResultadoLugar.ok(lugar);
        }
        if (lugar == null || !lugar.reservadoPor(reservaId)) {
            return ResultadoLugar.recusado(lugar);
        }
        Lugar vendido = lugar.vender();
        entrada.setValue(vendido);
        return ResultadoLugar.ok(vendido);
    }
}
