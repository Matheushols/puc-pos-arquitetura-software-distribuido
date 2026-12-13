package br.pucminas.plantao.modelo.servicos;

import br.pucminas.plantao.modelo.dados.ItemFila;
import br.pucminas.plantao.modelo.eventos.BarramentoEventos;
import br.pucminas.plantao.modelo.eventos.EventoFila;
import br.pucminas.plantao.modelo.eventos.Inscricao;
import br.pucminas.plantao.modelo.relogio.Relogio;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * RN06: on every tick, the model checks once (not once per screen) who crossed the target, and announces the
 * patients that became due for reassessment since the previous tick.
 */
@Component
public class VigiaTempoAlvo {

    private final ConsultasDoPlantao consultas;
    private final BarramentoEventos barramento;
    private final Inscricao inscricao;
    private Set<UUID> pendentes = Set.of();

    public VigiaTempoAlvo(ConsultasDoPlantao consultas, BarramentoEventos barramento, Relogio relogio) {
        this.consultas = consultas;
        this.barramento = barramento;
        this.inscricao = relogio.aCadaTique(this::verificar);
    }

    synchronized void verificar(Instant agora) {
        Set<UUID> atuais = consultas.alertasDeReavaliacao().stream()
                .map(ItemFila::atendimentoId)
                .collect(Collectors.toSet());
        Set<UUID> novos = new HashSet<>(atuais);
        novos.removeAll(pendentes);
        pendentes = atuais;
        if (!novos.isEmpty()) {
            barramento.publicar(new EventoFila.ReavaliacaoNecessaria(Set.copyOf(novos)));
        }
    }

    @PreDestroy
    void parar() {
        inscricao.cancelar();
    }
}
