package br.pucminas.rotaviva.central.canal;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/** Open channels by driver. A driver has one app: a new channel replaces the previous one. */
@Component
public class SessoesMotoristas {

    private final Map<Long, Sessao> porMotorista = new ConcurrentHashMap<>();

    /** Registers the identified session and closes the one it replaces. */
    public void registrar(Sessao sessao, int veiculoId) {
        sessao.identificar(veiculoId);
        Sessao anterior = porMotorista.put(sessao.motoristaId(), sessao);
        if (anterior != null && anterior != sessao) {
            anterior.substituida();
        }
        sessao.saida().aoEncerrar(() -> porMotorista.remove(sessao.motoristaId(), sessao));
    }

    public Optional<Sessao> doMotorista(long motoristaId) {
        return Optional.ofNullable(porMotorista.get(motoristaId)).filter(Sessao::aberta);
    }

    public Optional<Sessao> doVeiculo(int veiculoId) {
        return porMotorista.values().stream()
                .filter(sessao -> sessao.veiculoId() == veiculoId && sessao.aberta())
                .findFirst();
    }
}
