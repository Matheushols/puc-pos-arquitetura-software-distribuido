package br.pucminas.largada.inscricoes.dominio;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

public record Inscricao(UUID id, UUID provaId, String cpfHash, String nomeCifrado, boolean nomePublico, String categoria,
                        Integer numeroPeito, String chip, BigDecimal preco, Meio meio, String qrCode, Instant prazoOferta,
                        Instant reservadaAte, StatusInscricao status, Instant criadaEm) {

    public static Inscricao reservada(UUID provaId, String cpfHash, String nomeCifrado, boolean nomePublico,
                                      String categoria, BigDecimal preco, Meio meio, Instant prazoOferta, Instant agora) {
        return new Inscricao(UUID.randomUUID(), provaId, cpfHash, nomeCifrado, nomePublico, categoria, null, null,
                preco, meio, null, prazoOferta, null, StatusInscricao.RESERVADA, agora);
    }

    /** The clock of the payment starts when the charge exists: 15 minutes, or what is left of an offer. */
    public Instant prazoDePagamento(Instant agora) {
        return prazoOferta != null ? prazoOferta : agora.plus(ProvaAberta.PRAZO_DE_PAGAMENTO);
    }

    /** RN05: the chip carries the race and the number, so it is unique across races. */
    public static String chip(UUID provaId, int numeroPeito) {
        return "%s-%05d".formatted(provaId.toString().substring(0, 8).toUpperCase(Locale.ROOT), numeroPeito);
    }
}
