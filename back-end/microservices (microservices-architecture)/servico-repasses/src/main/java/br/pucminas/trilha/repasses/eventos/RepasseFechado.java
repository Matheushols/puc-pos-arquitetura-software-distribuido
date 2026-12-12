package br.pucminas.trilha.repasses.eventos;

import br.pucminas.trilha.plataforma.eventos.Evento;

import java.math.BigDecimal;

/** contratos/eventos/esquemas/RepasseFechado.json. */
public record RepasseFechado(String instrutorId, String competencia, BigDecimal total) implements Evento {

    @Override
    public String topico() {
        return "repasses";
    }

    @Override
    public String chave() {
        return instrutorId;
    }
}
