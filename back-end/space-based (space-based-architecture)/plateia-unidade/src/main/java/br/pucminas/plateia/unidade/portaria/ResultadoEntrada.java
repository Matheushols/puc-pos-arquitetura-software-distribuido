package br.pucminas.plateia.unidade.portaria;

import br.pucminas.plateia.modelo.TipoIngresso;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

/** RF10: always 200; the gate reads liberar and, for half price, checks the document of the masked CPF. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ResultadoEntrada(
        boolean liberar,
        Motivo motivo,
        String codigo,
        String setorId,
        String lugarId,
        TipoIngresso tipo,
        Boolean conferirDocumentoMeia,
        String cpf,
        Instant utilizadoEm) {

    public enum Motivo { QR_INVALIDO, INGRESSO_NAO_ENCONTRADO, JA_UTILIZADO }

    static ResultadoEntrada recusada(Motivo motivo) {
        return new ResultadoEntrada(false, motivo, null, null, null, null, null, null, null);
    }
}
