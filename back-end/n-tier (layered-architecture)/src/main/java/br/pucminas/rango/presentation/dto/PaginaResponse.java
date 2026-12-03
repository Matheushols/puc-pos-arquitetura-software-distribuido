package br.pucminas.rango.presentation.dto;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

public record PaginaResponse<T>(List<T> content, int page, int size, long totalElements) {

    public static <E, T> PaginaResponse<T> de(Page<E> pagina, Function<E, T> mapeador) {
        return new PaginaResponse<>(pagina.getContent().stream().map(mapeador).toList(),
                pagina.getNumber(), pagina.getSize(), pagina.getTotalElements());
    }
}
