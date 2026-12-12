package br.pucminas.trilha.assinaturas.eventos;

import br.pucminas.trilha.plataforma.eventos.Evento;

import java.util.UUID;

/** contratos/eventos/esquemas/PagamentoFalhou.json */
public record PagamentoFalhou(String alunoId, UUID cobrancaId, String origem, UUID referenciaId, int tentativa, String motivo) implements Evento {

    @Override
    public String topico() {
        return "assinaturas";
    }

    @Override
    public String chave() {
        return alunoId;
    }
}
