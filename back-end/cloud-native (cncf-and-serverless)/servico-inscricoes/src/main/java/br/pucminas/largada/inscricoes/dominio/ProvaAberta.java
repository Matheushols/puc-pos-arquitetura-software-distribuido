package br.pucminas.largada.inscricoes.dominio;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The copy of a race that matters for entries: opening, places, lots and categories. */
public record ProvaAberta(UUID id, String nome, Instant largada, Instant abertura, Instant cancelamentoAte, int vagas,
                          List<Lote> lotes, List<String> categorias) {

    /** RN01: the place is held for 15 minutes for the payment. */
    public static final Duration PRAZO_DE_PAGAMENTO = Duration.ofMinutes(15);
    /** RN04: the first of the waiting list has 2 hours to pay for a place given back. */
    public static final Duration PRAZO_DA_OFERTA = Duration.ofHours(2);

    public ProvaAberta {
        lotes = List.copyOf(lotes);
        categorias = List.copyOf(categorias);
    }

    public void exigirAberta(Instant agora) {
        if (agora.isBefore(abertura)) {
            throw new InscricaoRecusadaException("inscricoes-nao-abertas", "As inscrições abrem em " + abertura + ".");
        }
        if (!agora.isBefore(largada)) {
            throw new InscricaoRecusadaException("inscricoes-encerradas", "A prova já começou.");
        }
    }

    public void exigirCategoria(String categoria) {
        if (!categorias.contains(categoria)) {
            throw new InscricaoRecusadaException("categoria-inexistente", "Categoria " + categoria + " não existe nesta prova.");
        }
    }

    public void exigirPrazoDeCancelamento(Instant agora) {
        if (agora.isAfter(cancelamentoAte)) {
            throw new InscricaoRecusadaException("cancelamento-fora-do-prazo", "O prazo de desistência do regulamento terminou.");
        }
    }

    /** RN03: the first lot that still holds. The last one has no end, so there is always a price. */
    public Lote loteAtual(Instant agora, int vendidasAntes) {
        return lotes.stream().filter(lote -> lote.valePara(agora, vendidasAntes)).findFirst().orElse(lotes.getLast());
    }
}
