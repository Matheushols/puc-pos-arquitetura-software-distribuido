package br.pucminas.garagem.interacoes.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/** A purchase offer (RN09). It is immutable: each step of the negotiation returns the next state. */
public record Proposta(UUID id, UUID anuncioId, UUID compradorId, BigDecimal valor, BigDecimal valorContraproposta,
        StatusProposta status, Instant criadaEm, Instant expiraEm) {

    private static final BigDecimal FRACAO_MINIMA = new BigDecimal("0.70");
    private static final Duration VALIDADE = Duration.ofHours(48);

    public static BigDecimal minimo(BigDecimal precoAnunciado) {
        return precoAnunciado.multiply(FRACAO_MINIMA).setScale(2, RoundingMode.CEILING);
    }

    public static Proposta abrir(UUID anuncioId, UUID compradorId, BigDecimal valor, Instant agora) {
        return new Proposta(UUID.randomUUID(), anuncioId, compradorId, valor, null, StatusProposta.ABERTA, agora,
                agora.plus(VALIDADE));
    }

    public boolean expirou(Instant agora) {
        return status.emNegociacao() && !agora.isBefore(expiraEm);
    }

    public Proposta com(StatusProposta novo) {
        return new Proposta(id, anuncioId, compradorId, valor, valorContraproposta, novo, criadaEm, expiraEm);
    }

    /** The other side gets a new 48 hours to answer. */
    public Proposta contrapropor(BigDecimal novoValor, Instant agora) {
        return new Proposta(id, anuncioId, compradorId, valor, novoValor, StatusProposta.CONTRAPROPOSTA, criadaEm,
                agora.plus(VALIDADE));
    }
}
