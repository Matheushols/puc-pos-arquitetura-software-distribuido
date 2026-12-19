package br.pucminas.martelo.aplicacao.portas;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import br.pucminas.martelo.dominio.Arremate;

public interface Arremates {

    void incluir(UUID loteId, Arremate arremate, Instant agora);

    Map<UUID, Arremate> doLeilao(UUID leilaoId);
}
