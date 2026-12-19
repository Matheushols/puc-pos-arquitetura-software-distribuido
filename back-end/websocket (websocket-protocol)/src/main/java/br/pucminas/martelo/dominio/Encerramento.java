package br.pucminas.martelo.dominio;

import java.util.Optional;

public record Encerramento(EventoLote evento, Optional<Arremate> arremate) {
}
