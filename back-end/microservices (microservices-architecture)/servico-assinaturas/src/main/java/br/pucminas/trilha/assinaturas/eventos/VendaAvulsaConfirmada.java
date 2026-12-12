package br.pucminas.trilha.assinaturas.eventos;

import br.pucminas.trilha.plataforma.eventos.Evento;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** contratos/eventos/esquemas/VendaAvulsaConfirmada.json */
public record VendaAvulsaConfirmada(UUID compraId, String alunoId, String cursoId, BigDecimal valor, Instant pagaEm) implements Evento {

    @Override
    public String topico() {
        return "assinaturas";
    }

    @Override
    public String chave() {
        return alunoId;
    }
}
