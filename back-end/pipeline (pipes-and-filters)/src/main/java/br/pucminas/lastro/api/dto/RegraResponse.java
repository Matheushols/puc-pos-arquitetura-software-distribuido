package br.pucminas.lastro.api.dto;

import br.pucminas.lastro.dominio.Sentido;

public record RegraResponse(long id, String texto, Sentido sentido, String categoria, int prioridade,
                            boolean registrarSemTitulo) {
}
