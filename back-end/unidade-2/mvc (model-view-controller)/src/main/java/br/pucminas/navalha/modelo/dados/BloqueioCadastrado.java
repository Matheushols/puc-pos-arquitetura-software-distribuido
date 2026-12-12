package br.pucminas.navalha.modelo.dados;

import java.time.LocalDateTime;

public record BloqueioCadastrado(long id, String profissional, LocalDateTime inicio, LocalDateTime fim, String motivo) {
}
