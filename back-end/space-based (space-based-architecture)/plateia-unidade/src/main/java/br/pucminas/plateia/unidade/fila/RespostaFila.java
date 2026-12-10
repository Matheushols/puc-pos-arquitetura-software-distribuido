package br.pucminas.plateia.unidade.fila;

import br.pucminas.plateia.modelo.EstadoFila;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

/** RF02 and RN04: position, an honest estimate and the sold out warning (section 14). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RespostaFila(
        String tokenFila,
        EstadoFila estado,
        Long posicao,
        Long pessoasAFrente,
        Long estimativaMinutos,
        Integer ingressosRestantesAproximados,
        Aviso aviso,
        String mensagem,
        String tokenAdmissao,
        Instant admitidoAte) {

    public enum Aviso { PROVAVEL_ESGOTAR_ANTES, ESGOTADO }
}
