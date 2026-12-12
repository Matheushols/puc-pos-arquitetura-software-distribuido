package br.pucminas.trilha.assinaturas.eventos;

import br.pucminas.trilha.plataforma.eventos.Evento;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** contratos/eventos/esquemas/AssinaturaCobrada.json */
public record AssinaturaCobrada(UUID assinaturaId, UUID cobrancaId, String alunoId, BigDecimal valor, Instant cobradaEm) implements Evento {

    @Override
    public String topico() {
        return "assinaturas";
    }

    @Override
    public String chave() {
        return alunoId;
    }
}
