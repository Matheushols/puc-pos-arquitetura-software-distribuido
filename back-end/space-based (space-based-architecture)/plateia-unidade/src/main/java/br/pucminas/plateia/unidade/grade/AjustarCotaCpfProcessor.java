package br.pucminas.plateia.unidade.grade;

import br.pucminas.plateia.modelo.CotaCpf;
import com.hazelcast.map.EntryProcessor;

import java.util.Map;

/** RN09: adds (positive) or gives back (negative) tickets of one CPF, never past the limit of 4. */
public record AjustarCotaCpfProcessor(String hashCpf, int quantidade)
        implements EntryProcessor<String, CotaCpf, Boolean> {

    @Override
    public Boolean process(Map.Entry<String, CotaCpf> entrada) {
        CotaCpf cota = entrada.getValue() == null ? new CotaCpf(hashCpf, 0) : entrada.getValue();
        if (quantidade > 0 && !cota.cabe(quantidade)) {
            return false;
        }
        CotaCpf nova = cota.somar(quantidade);
        entrada.setValue(nova.ingressos() <= 0 ? null : nova);
        return true;
    }
}
