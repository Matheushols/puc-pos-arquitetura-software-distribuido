package br.pucminas.garagem.anuncios.graphql;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.graphql.data.federation.EntityMapping;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.stereotype.Controller;

import br.pucminas.garagem.anuncios.dominio.Anuncio;
import br.pucminas.garagem.anuncios.dominio.Anuncios;
import br.pucminas.garagem.plataforma.paginacao.Id;

/** Resolves {@code _entities}: the whole batch of representations in a single query. */
@Controller
class AnuncioEntityResolver {

    private final Anuncios anuncios;

    AnuncioEntityResolver(Anuncios anuncios) {
        this.anuncios = anuncios;
    }

    /** Same order as the representations, with null where the ad does not exist. */
    @EntityMapping("Anuncio")
    List<Anuncio> anuncios(@Argument List<String> idList) {
        List<UUID> ids = idList.stream().map(Id.ANUNCIO::ler).flatMap(Optional::stream).distinct().toList();
        Map<UUID, Anuncio> encontrados = ids.isEmpty() ? Map.of() : anuncios.porIds(ids).stream()
                .collect(Collectors.toMap(Anuncio::id, Function.identity()));
        return idList.stream().map(id -> Id.ANUNCIO.ler(id).map(encontrados::get).orElse(null)).toList();
    }

    @EntityMapping("Vendedor")
    List<Vendedor> vendedores(@Argument List<String> idList) {
        return idList.stream().map(id -> Id.VENDEDOR.ler(id).map(Vendedor::new).orElse(null)).toList();
    }
}
