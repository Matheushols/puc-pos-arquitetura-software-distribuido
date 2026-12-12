package br.pucminas.trilha.assinaturas.eventos;

import br.pucminas.trilha.plataforma.eventos.Evento;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** contratos/eventos/esquemas/Reembolsado.json: the start of the saga of section 9.4. */
public record Reembolsado(String alunoId, String origem, UUID referenciaId, String cursoId, BigDecimal valor, Instant cobradoEm, Instant reembolsadoEm) implements Evento {

    @Override
    public String topico() {
        return "assinaturas";
    }

    @Override
    public String chave() {
        return alunoId;
    }
}
