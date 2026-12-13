package br.pucminas.plantao.modelo.eventos;

import java.util.Set;
import java.util.UUID;

/**
 * Section 8.3: how the model tells the ViewModels that something changed, without knowing them. The events carry
 * identifiers only; each ViewModel asks the model for the state it shows.
 */
public sealed interface EventoFila {

    record PacienteChegou(UUID atendimentoId) implements EventoFila {
    }

    record PacienteClassificado(UUID atendimentoId) implements EventoFila {
    }

    record PacienteReclassificado(UUID atendimentoId) implements EventoFila {
    }

    record PacienteChamado(UUID atendimentoId, UUID consultorioId, int tentativa) implements EventoFila {
    }

    record AtendimentoEncerrado(UUID atendimentoId) implements EventoFila {
    }

    record ConsultorioAlterado(UUID consultorioId) implements EventoFila {
    }

    record ReavaliacaoNecessaria(Set<UUID> atendimentos) implements EventoFila {
    }
}
