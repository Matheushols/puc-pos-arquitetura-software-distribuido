package br.pucminas.pulso.acesso.api.dto;

import br.pucminas.pulso.acesso.dominio.Catraca;

import java.time.Instant;

public record CatracaResponse(Long id, Long unidadeId, String identificador, Instant ultimaListaEm) {

    public static CatracaResponse de(Catraca catraca) {
        return new CatracaResponse(catraca.getId(), catraca.getUnidadeId(), catraca.getIdentificador(),
                catraca.getUltimaListaEm());
    }
}
