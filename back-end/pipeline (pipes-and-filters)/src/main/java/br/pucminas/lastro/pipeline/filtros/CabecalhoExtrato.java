package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.dominio.FormatoExtrato;

import java.time.LocalDate;

/**
 * What the reader learns from the file before emitting any entry.
 *
 * @param inicio     DTSTART of the statement; null when the format does not declare a period
 * @param fim        DTEND of the statement; null when the format does not declare a period
 * @param padraoData pattern the normalizer uses to read the raw dates (RN05)
 */
public record CabecalhoExtrato(FormatoExtrato formato, LocalDate inicio, LocalDate fim, int quantidadeLancamentos,
                               String padraoData) {
}
