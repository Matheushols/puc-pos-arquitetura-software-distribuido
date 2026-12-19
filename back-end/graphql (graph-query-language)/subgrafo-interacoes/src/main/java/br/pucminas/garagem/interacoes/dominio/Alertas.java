package br.pucminas.garagem.interacoes.dominio;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface Alertas {

    /** One alert for each buyer who favorited the ad. */
    List<AlertaDePreco> criar(UUID anuncioId, BigDecimal precoAnterior, BigDecimal precoNovo, Instant quando);

    List<AlertaDePreco> pendentes(UUID compradorId);

    void marcarEntregues(Collection<Long> ids, Instant quando);
}
